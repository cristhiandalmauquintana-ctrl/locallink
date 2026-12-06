# Copyright 2026. Licensed under the Apache License, Version 2.0
import os, uuid, qrcode, socket
from fastapi import FastAPI, WebSocket, WebSocketDisconnect, UploadFile, File
from fastapi.responses import HTMLResponse, FileResponse
from fastapi.staticfiles import StaticFiles

app = FastAPI()
UPLOAD_DIR = "/root/locallink/uploads"
os.makedirs(UPLOAD_DIR, exist_ok=True)
clients = set()

def my_ip():
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    s.connect(("8.8.8.8", 80)); ip = s.getsockname()[0]; s.close(); return ip

@app.get("/", response_class=HTMLResponse)
def index():
    return open(os.path.join(os.path.dirname(__file__), "static", "index.html")).read()

@app.get("/qr")
def qr():
    url = f"http://{my_ip()}:8787"
    path = "/tmp/locallink_qr.png"
    qrcode.make(url).save(path)
    return FileResponse(path)

@app.websocket("/ws")
async def ws_endpoint(ws: WebSocket):
    await ws.accept(); clients.add(ws)
    try:
        while True:
            data = await ws.receive_text()
            for c in list(clients):
                if c is not ws:
                    await c.send_text(data)
    except WebSocketDisconnect:
        clients.discard(ws)

@app.post("/upload")
async def upload(file: UploadFile = File(...)):
    fid = str(uuid.uuid4())
    path = os.path.join(UPLOAD_DIR, fid + "_" + file.filename)
    with open(path, "wb") as f:
        f.write(await file.read())
    return {"ok": True, "name": file.filename, "url": f"/files/{os.path.basename(path)}"}

app.mount("/files", StaticFiles(directory=UPLOAD_DIR), name="files")
