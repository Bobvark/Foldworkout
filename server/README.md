# 4Lifting Companion Server

Self-hosted FastAPI + SQLite web dashboard for **4Lifting** (progress trends, conflict matrix editor, exercise weights/exclusions, and roast alarms).

## Quick Start (Python)

```bash
cd server
python -m venv .venv
source .venv/bin/activate   # Windows: .venv\Scripts\activate
pip install -r requirements.txt

cp .env.example .env
# Edit .env and set SYNC_API_TOKEN to a strong secret

export SYNC_API_TOKEN="your-secret-token"
uvicorn main:app --host 0.0.0.0 --port 8000
```

## Quick Start (Docker)

```bash
cd server
docker build -t 4lifting-server .
docker run -d \
  --name 4lifting-server \
  -p 8000:8000 \
  -e SYNC_API_TOKEN="your-secret-token" \
  -v $(pwd)/data:/app/data \
  4lifting-server
```

## Connecting Your Phone

1. Open **4Lifting → Settings → Companion Server Sync**.
2. Enter your server URL (e.g. `http://192.168.1.50:8000` or `https://lifting.yourdomain.com`) and your `SYNC_API_TOKEN`.
3. Every time you finish a workout, the app automatically pushes your logs and pulls any rule/weight edits you made on the website.
