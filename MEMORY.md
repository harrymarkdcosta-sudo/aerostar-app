---
name: aerostar-server-setup
description: Set up Node.js server for Aerostar app with real-time data synchronization
metadata:
  type: project
---

Set up Node.js server for the Aerostar hotel operations app. The server runs on port 3000 with Express and Socket.IO, providing:

- REST API at `/api/data` for CRUD operations
- Real-time updates via WebSocket (Socket.IO)
- Health check at `/api/health`

The app now has automatic data synchronization:
- Polls server every 30 seconds for updates
- Listens for real-time Socket.IO updates
- Falls back to localStorage if server is unavailable
- Syncs changes back to localStorage

Files created/modified:
- `aerostar-server/server.js` - Node.js server entry point
- `aerostar-server/package.json` - Node dependencies (express, socket.io)
- `aerostar-source/aerostar/android/app/src/main/assets/index.html` - Updated to fetch/sync data from server
- `aerostar-source/aerostar/android/app/src/main/java/com/aerosta/MainActivity.kt` - Fetches initial data from server
- `aerostar-source/aerostar/.github/workflows/apk.yml` - GitHub Actions workflow for building and deploying APK with server

To start the server: `node server.js` from the `aerostar-server` directory.