# DevPad Realtime

A production-ready, real-time collaborative code editor powered by **React**, **Monaco Editor**, **Yjs**, **Socket.IO**, and **Java Spring Boot**, containerized with **Docker** and deployed on **AWS ECS**.

## Live Deployment
- **Deployed URL (AWS ECS + ALB)**: [http://docker-aws-alb-1240578941.ap-southeast-2.elb.amazonaws.com](http://docker-aws-alb-1240578941.ap-southeast-2.elb.amazonaws.com)

## Features
- **Real-Time Collaborative Editing**: Conflict-free CRDT synchronization via Yjs and Monaco Editor.
- **Live User Presence**: Active collaborators list using Yjs awareness over Socket.IO.
- **Unified Single-Port Architecture**: Spring Boot serves the built React frontend, `/health` endpoint, and proxies `/socket.io/**` (HTTP polling + WebSocket) on port `3000`.
- **Production Ready**: Containerized with a multi-stage Docker build and deployed on **AWS ECS** with health checks enabled (`/health`).

## Tech Stack
- **Frontend**: React 19, Vite, Tailwind CSS, Monaco Editor, Yjs (`y-monaco`, `y-socket.io`)
- **Backend**: Java 21, Spring Boot 3.4.3, Netty-SocketIO (`2.0.11`)
- **Deployment**: Multi-stage Docker (`node:20-alpine`, `maven:3.9-eclipse-temurin-21-alpine`, `eclipse-temurin:21-jre-alpine`), AWS ECS

## Running Locally with Docker
```bash
docker build -t devpad-realtime -f dockerfile .
docker run -p 3000:3000 devpad-realtime
```

Then open `http://localhost:3000` in your browser.

## Health Check
```http
GET /health
```
Returns:
```json
{
  "message": "ok",
  "success": true
}
```

