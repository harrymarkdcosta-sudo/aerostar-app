const express = require('express');
const http = require('http');
const { Server: SocketIOServer } = require('socket.io');
const fs = require('fs');
const path = require('path');

const app = express();
const server = http.createServer(app);
const io = new SocketIOServer(server, {
  cors: {
    origin: "*",
    methods: ["GET", "POST"]
  }
});

// In-memory storage (in production, use a real database like MongoDB or PostgreSQL)
let appData = {
  ver: 1,
  users: [],
  hotels: [],
  agents: [],
  roomTypes: [],
  caterers: [],
  allot: [],
  releases: [],
  dayMeta: {},
  bookings: [],
  audit: [],
  notes: [],
  views: [],
  seq: 4000
};

// Load initial data from localStorage if available (for migration)
const dataDir = path.join(__dirname, 'data');
if (fs.existsSync(dataDir)) {
  try {
    const files = fs.readdirSync(dataDir);
    for (const file of files) {
      const content = fs.readFileSync(path.join(dataDir, file), 'utf8');
      try {
        const parsed = JSON.parse(content);
        // Merge loaded data with existing
        if (parsed.users) appData.users = [...new Set([...appData.users, ...parsed.users])];
        if (parsed.hotels) appData.hotels = [...new Set([...appData.hotels, ...parsed.hotels])];
        // ... more merges as needed
      } catch (e) {
        console.log(`Could not parse ${file}: ${e.message}`);
      }
    }
  } catch (e) {
    console.log(`Error reading data dir: ${e.message}`);
  }
}

// API: Get all app data
app.get('/api/data', (req, res) => {
  res.json(appData);
});

// API: Update app data
app.post('/api/data', express.json(), (req, res) => {
  const updates = req.body;
  // Deep merge updates
  Object.assign(appData, updates);

  // Broadcast to all connected clients
  io.emit('data-update', appData);

  res.json({ status: 'ok', seq: appData.seq++ });
});

// API: Health check
app.get('/api/health', (req, res) => {
  res.json({ status: 'ok', timestamp: new Date().toISOString() });
});

// Serve the index.html from the assets folder
app.use(express.static(path.join(__dirname, '../aerostar-source/aerostar/android/app/src/main/assets')));

// Handle Socket.IO connections for real-time updates
io.on('connection', (socket) => {
  console.log('Client connected');
  socket.emit('data-update', appData);

  socket.on('disconnect', () => {
    console.log('Client disconnected');
  });
});

const PORT = process.env.PORT || 3000;
server.listen(PORT, () => {
  console.log(`Aerostar Server running on port ${PORT}`);
});

module.exports = { app, server, io };