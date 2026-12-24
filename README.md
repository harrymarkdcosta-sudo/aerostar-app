# aerostar-app
Android app with real-time data sync via Node.js + Socket.IO. Automatic updates, offline fallback, and GitHub Actions CI/CD
// ==========================================
// 1. BACKEND SERVER: aerostar-server/server.js
// ==========================================
const express = require('express');
const http = require('http');
const { Server: SocketIOServer } = require('socket.io');
const fs = require('fs');
const path = require('path');

const app = express();
const server = http.createServer(app);
const io = new SocketIOServer(server, {
  cors: { origin: "*", methods: ["GET", "POST"] }
});

let appData = {
  ver: 1, users: [], hotels: [], agents: [], roomTypes: [],
  caterers: [], allot: [], releases: [], dayMeta: {},
  bookings: [], audit: [], notes: [], views: [], seq: 4000
};

app.get('/api/data', (req, res) => res.json(appData));

app.post('/api/data', express.json(), (req, res) => {
  const updates = req.body;
  Object.assign(appData, updates);
  io.emit('data-update', appData);
  res.json({ status: 'ok', seq: appData.seq++ });
});

app.get('/api/health', (req, res) => res.json({ status: 'ok', timestamp: new Date().toISOString() }));

app.use(express.static(path.join(__dirname, '../aerostar-source/aerostar/android/app/src/main/assets')));

io.on('connection', (socket) => {
  console.log('Client connected:', socket.id);
  socket.emit('data-update', appData);
  socket.on('disconnect', () => console.log('Client disconnected:', socket.id));
});

const PORT = process.env.PORT || 3000;
server.listen(PORT, () => console.log(`Aerostar Server running on port ${PORT}`));


// ==========================================
// 2. SERVER CONFIG: aerostar-server/package.json
// ==========================================
/*
{
  "name": "aerostar-server",
  "version": "1.0.0",
  "description": "Aerostar Alliance Hotel Operations Backend Server",
  "main": "server.js",
  "scripts": { "start": "node server.js", "dev": "nodemon server.js" },
  "dependencies": { "express": "^4.18.2", "socket.io": "^4.7.2" },
  "engines": { "node": ">=18.0.0" }
}
*/


// ==========================================
// 3. ANDROID MAIN ACTIVITY: MainActivity.kt
// ==========================================
/*
package com.aerostar.ops
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.print.PrintManager
import android.util.Base64
import android.webkit.*
import androidx.webkit.WebViewAssetLoader

class MainActivity : Activity() {
  private lateinit var web: WebView
  private var picker: ValueCallback<Array<Uri>>? = null
  private var pending: ByteArray? = null

  private val hooks = """
    (()=>{ if(window.hooked)return; window.hooked=true;
    const save=a=>fetch(a.href).then(r=>r.blob()).then(b=>{const f=new FileReader();
      f.onload=()=>Native.save(a.download||'export',b.type,f.result.split(',')[1]);f.readAsDataURL(b)});
    const click=HTMLAnchorElement.prototype.click;
    HTMLAnchorElement.prototype.click=function(){this.hasAttribute('download')?save(this):click.call(this)};
    document.addEventListener('click',e=>{const a=e.target.closest('a[download]');if(a){e.preventDefault();save(a)}},true);
    window.print=()=>Native.print(); })()
  """

  override fun onCreate(state: Bundle?) {
    super.onCreate(state)
    web = WebView(this); setContentView(web)
    web.settings.javaScriptEnabled = true
    web.settings.domStorageEnabled = true
    
    val loader = WebViewAssetLoader.Builder()
      .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this)).build()
    
    web.webViewClient = object : WebViewClient() {
      override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest) = loader.shouldInterceptRequest(r.url)
      override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = r.url.host != "appassets.androidplatform.net"
      override fun onPageFinished(v: WebView, url: String) = v.evaluateJavascript(hooks, null)
    }
    
    web.webChromeClient = object : WebChromeClient() {
      override fun onShowFileChooser(v: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
        picker?.onReceiveValue(null); picker = cb
        startActivityForResult(p.createIntent(), 1); return true
      }
    }
    web.addJavascriptInterface(Bridge(), "Native")
    fetchServerData()
    web.loadUrl("https://appassets.androidplatform.net/assets/index.html")
  }

  private fun fetchServerData() {
    val request = java.net.URL("http://10.0.2.2:3000/api/data")
    Thread {
      try {
        val connection = request.openConnection()
        connection.connectTimeout = 5000
        connection.readTimeout = 5000
        connection.inputStream.use { it.readBytes() }
      } catch (e: Exception) {}
    }.start()
  }

  inner class Bridge {
    @JavascriptInterface fun save(name: String, mime: String, data: String) = runOnUiThread {
      pending = Base64.decode(data, Base64.DEFAULT)
      startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
        .setType(mime.substringBefore(';').ifEmpty { "application/octet-stream" }).putExtra(Intent.EXTRA_TITLE, name), 2)
    }
    @JavascriptInterface fun print() = runOnUiThread {
      (getSystemService(PRINT_SERVICE) as PrintManager).print("Aerostar", web.createPrintDocumentAdapter("Aerostar"), null)
    }
  }

  override fun onActivityResult(req: Int, res: Int, data: Intent?) {
    if (req == 1) { picker?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data)); picker = null }
    if (req == 2) {
      val uri = data?.data; val bytes = pending
      if (res == RESULT_OK && uri != null && bytes != null) contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
      pending = null
    }
  }
}
*/


// ==========================================
// 4. CI/CD WORKFLOW: .github/workflows/apk.yml
// ==========================================
/*
name: Build, Deploy & Update Aerostar APK

on:
  push:
    branches: [ main, develop ]
  workflow_dispatch:

jobs:
  build-apk:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-node@v4
        with: { node-version: '18' }
      - run: cd server && npm install
      - run: cd android && ./gradlew assembleDebug
      - uses: actions/upload-artifact@v4
        with: { name: Aerostar-APK, path: android/app/build/outputs/apk/debug/app-debug.apk }
      - uses: railwayapp/railway-cli-action@v1
        with: { railway-token: ${{ secrets.RAILWAY_TOKEN }}, service-id: aerostar-server }
      - run: |
          railway up
          railway variable-set PORT=8080
*/


// ==========================================
// 5. LAUNCH CONFIG: .claude/launch.json
// ==========================================
/*
{
  "version": "0.0.1",
  "configurations": [
    {
      "name": "Aerostar Server",
      "runtimeExecutable": "node",
      "runtimeArgs": ["server.js"],
      "port": 3000,
      "url": "http://localhost:3000"
    }
  ]
}
*/
