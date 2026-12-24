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

  // Routes blob downloads and printing to Android, which WebView ignores by default.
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
    // https origin so that password hashing (crypto.subtle) works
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
    web.loadUrl("https://appassets.androidplatform.net/assets/index.html")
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
