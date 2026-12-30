import os
import sqlite3
import time
from contextlib import contextmanager
from pathlib import Path
from typing import List, Optional

from fastapi import Depends, FastAPI, Header, HTTPException
from fastapi.responses import FileResponse
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel

DB_PATH = os.environ.get("DB_PATH", "data/4lifting.db")
SYNC_API_TOKEN = os.environ.get("SYNC_API_TOKEN", "").strip()

Path(DB_PATH).parent.mkdir(parents=True, exist_ok=True)

app = FastAPI(title="4Lifting Companion Server")
STATIC_DIR = Path(__file__).parent / "static"
STATIC_DIR.mkdir(exist_ok=True)
app.mount("/static", StaticFiles(directory=str(STATIC_DIR)), name="static")


@contextmanager
def get_db():
    conn = sqlite3.connect(DB_PATH)
    conn.row_factory = sqlite3.Row
    try:
        yield conn
        conn.commit()
    finally:
        conn.close()


def init_db():
    with get_db() as conn:
        conn.executescript(
            """
            CREATE TABLE IF NOT EXISTS baselines (
                exerciseName TEXT PRIMARY KEY,
                muscleGroup TEXT NOT NULL,
                equipment TEXT NOT NULL,
                lastWeightLbs REAL NOT NULL,
                maxWeightLbs REAL NOT NULL,
                targetReps INTEGER NOT NULL,
                averageReps INTEGER NOT NULL,
                isBodyweight INTEGER NOT NULL DEFAULT 0,
                isTimeBased INTEGER NOT NULL DEFAULT 0,
                defaultDurationSec INTEGER NOT NULL DEFAULT 0,
                isBlacklisted INTEGER NOT NULL DEFAULT 0,
                skipUntilEpochDay INTEGER,
                lastPerformedDate TEXT
            );
            CREATE TABLE IF NOT EXISTS workout_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                clientLogKey TEXT UNIQUE,
                date TEXT NOT NULL,
                exerciseName TEXT NOT NULL,
                reps INTEGER NOT NULL,
                weightLbs REAL NOT NULL,
                durationSeconds INTEGER NOT NULL DEFAULT 0,
                circuitLabel TEXT NOT NULL DEFAULT '',
                roundNumber INTEGER NOT NULL DEFAULT 0
            );
            CREATE TABLE IF NOT EXISTS conflicts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                exerciseA TEXT NOT NULL,
                exerciseB TEXT NOT NULL,
                UNIQUE(exerciseA, exerciseB)
            );
            CREATE TABLE IF NOT EXISTS workout_alarms (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                hour INTEGER NOT NULL,
                minute INTEGER NOT NULL,
                daysCsv TEXT NOT NULL,
                label TEXT NOT NULL,
                enabled INTEGER NOT NULL DEFAULT 1
            );
            CREATE TABLE IF NOT EXISTS server_meta (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            );
            """
        )


init_db()


def verify_token(authorization: Optional[str] = Header(default=None)):
    if not SYNC_API_TOKEN:
        return
    expected = f"Bearer {SYNC_API_TOKEN}"
    if authorization != expected:
        raise HTTPException(status_code=401, detail="Invalid or missing SYNC_API_TOKEN")


class BaselineDto(BaseModel):
    exerciseName: str
    muscleGroup: str
    equipment: str
    lastWeightLbs: float
    maxWeightLbs: float
    targetReps: int
    averageReps: int
    isBodyweight: bool = False
    isTimeBased: bool = False
    defaultDurationSec: int = 0
    isBlacklisted: bool = False
    skipUntilEpochDay: Optional[int] = None
    lastPerformedDate: Optional[str] = None


class LogDto(BaseModel):
    date: str
    exerciseName: str
    reps: int
    weightLbs: float
    durationSeconds: int = 0
    circuitLabel: str = ""
    roundNumber: int = 0


class ConflictDto(BaseModel):
    exerciseA: str
    exerciseB: str


class AlarmDto(BaseModel):
    hour: int
    minute: int
    daysCsv: str = "1,2,3,4,5"
    label: str = "Morning Workout"
    enabled: bool = True


class SyncPayload(BaseModel):
    baselines: List[BaselineDto] = []
    logs: List[LogDto] = []
    conflicts: List[ConflictDto] = []
    alarms: List[AlarmDto] = []
    cardioTargetSeconds: int = 600


class BaselinePatch(BaseModel):
    lastWeightLbs: Optional[float] = None
    targetReps: Optional[int] = None
    isBlacklisted: Optional[bool] = None
    skipUntilEpochDay: Optional[int] = None
    clearSkip: bool = False


@app.get("/")
def serve_dashboard():
    return FileResponse(str(STATIC_DIR / "index.html"))


@app.get("/api/health")
def health():
    return {"status": "ok", "authRequired": bool(SYNC_API_TOKEN)}


@app.post("/api/sync/workout", dependencies=[Depends(verify_token)])
def sync_workout(payload: SyncPayload):
    with get_db() as conn:
        for b in payload.baselines:
            conn.execute(
                """
                INSERT INTO baselines (
                    exerciseName, muscleGroup, equipment, lastWeightLbs, maxWeightLbs,
                    targetReps, averageReps, isBodyweight, isTimeBased, defaultDurationSec,
                    isBlacklisted, skipUntilEpochDay, lastPerformedDate
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(exerciseName) DO UPDATE SET
                    muscleGroup=excluded.muscleGroup,
                    equipment=excluded.equipment,
                    lastWeightLbs=excluded.lastWeightLbs,
                    maxWeightLbs=MAX(baselines.maxWeightLbs, excluded.maxWeightLbs),
                    targetReps=excluded.targetReps,
                    averageReps=excluded.averageReps,
                    isBlacklisted=excluded.isBlacklisted,
                    skipUntilEpochDay=excluded.skipUntilEpochDay,
                    lastPerformedDate=excluded.lastPerformedDate
                """,
                (
                    b.exerciseName, b.muscleGroup, b.equipment, b.lastWeightLbs, b.maxWeightLbs,
                    b.targetReps, b.averageReps, int(b.isBodyweight), int(b.isTimeBased),
                    b.defaultDurationSec, int(b.isBlacklisted), b.skipUntilEpochDay, b.lastPerformedDate,
                ),
            )

        for idx, log in enumerate(payload.logs):
            key = f"{log.date}|{log.exerciseName}|{log.circuitLabel}|{log.roundNumber}|{log.weightLbs}|{log.reps}|{log.durationSeconds}|{idx}"
            conn.execute(
                """
                INSERT OR IGNORE INTO workout_logs (
                    clientLogKey, date, exerciseName, reps, weightLbs, durationSeconds, circuitLabel, roundNumber
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (key, log.date, log.exerciseName, log.reps, log.weightLbs, log.durationSeconds, log.circuitLabel, log.roundNumber),
            )

        for c in payload.conflicts:
            a, b_ex = sorted([c.exerciseA, c.exerciseB])
            conn.execute("INSERT OR IGNORE INTO conflicts (exerciseA, exerciseB) VALUES (?, ?)", (a, b_ex))

        if payload.alarms:
            existing = conn.execute("SELECT COUNT(*) FROM workout_alarms").fetchone()[0]
            if existing == 0:
                for al in payload.alarms:
                    conn.execute(
                        "INSERT INTO workout_alarms (hour, minute, daysCsv, label, enabled) VALUES (?, ?, ?, ?, ?)",
                        (al.hour, al.minute, al.daysCsv, al.label, int(al.enabled)),
                    )

        conn.execute(
            "INSERT OR REPLACE INTO server_meta (key, value) VALUES ('cardioTargetSeconds', ?)",
            (str(payload.cardioTargetSeconds),),
        )
        conn.execute(
            "INSERT OR REPLACE INTO server_meta (key, value) VALUES ('lastSyncEpochMs', ?)",
            (str(int(time.time() * 1000)),),
        )
    return {"ok": True}


@app.get("/api/sync/pull", dependencies=[Depends(verify_token)])
def sync_pull():
    with get_db() as conn:
        baselines = [dict(r) for r in conn.execute("SELECT * FROM baselines ORDER BY exerciseName").fetchall()]
        conflicts = [dict(r) for r in conn.execute("SELECT * FROM conflicts ORDER BY exerciseA, exerciseB").fetchall()]
        alarms = [dict(r) for r in conn.execute("SELECT * FROM workout_alarms ORDER BY hour, minute").fetchall()]
    for b in baselines:
        b["isBodyweight"] = bool(b["isBodyweight"])
        b["isTimeBased"] = bool(b["isTimeBased"])
        b["isBlacklisted"] = bool(b["isBlacklisted"])
    for al in alarms:
        al["enabled"] = bool(al["enabled"])
    return {"baselines": baselines, "conflicts": conflicts, "alarms": alarms}


@app.get("/api/dashboard", dependencies=[Depends(verify_token)])
def get_dashboard():
    with get_db() as conn:
        logs = [dict(r) for r in conn.execute("SELECT * FROM workout_logs ORDER BY date ASC, id ASC").fetchall()]
        baselines = [dict(r) for r in conn.execute("SELECT * FROM baselines ORDER BY exerciseName").fetchall()]
        conflicts = [dict(r) for r in conn.execute("SELECT * FROM conflicts ORDER BY exerciseA, exerciseB").fetchall()]
        alarms = [dict(r) for r in conn.execute("SELECT * FROM workout_alarms ORDER BY hour, minute").fetchall()]
        meta_rows = conn.execute("SELECT * FROM server_meta").fetchall()
        meta = {r["key"]: r["value"] for r in meta_rows}

    real_logs = [l for l in logs if l["circuitLabel"] in ("A", "B", "Cardio", "Cardio (Quit Early)", "Imported")]
    workout_dates = sorted({l["date"] for l in real_logs})
    total_volume = sum((l["weightLbs"] or 0.0) * (l["reps"] or 0) for l in real_logs if l["weightLbs"] > 0)

    # Weekly volume trend
    weekly = {}
    for l in real_logs:
        if l["weightLbs"] > 0 and l["reps"] > 0:
            wk = l["date"][:7]  # YYYY-MM
            weekly[wk] = weekly.get(wk, 0.0) + (l["weightLbs"] * l["reps"])

    # Per-exercise "Getting Better or Worse" analysis
    by_ex = {}
    for l in real_logs:
        if l["circuitLabel"] in ("Cardio", "Cardio (Quit Early)"):
            continue
        by_ex.setdefault(l["exerciseName"], []).append(l)

    progress_list = []
    for ex_name, entries in by_ex.items():
        by_date = {}
        for e in entries:
            score = (e["weightLbs"] * max(1, e["reps"])) if e["weightLbs"] > 0 else float(e["reps"] or e["durationSeconds"])
            if e["date"] not in by_date or score > by_date[e["date"]]["score"]:
                by_date[e["date"]] = {
                    "date": e["date"],
                    "weightLbs": e["weightLbs"],
                    "reps": e["reps"],
                    "durationSeconds": e["durationSeconds"],
                    "score": score,
                }
        ordered = [by_date[d] for d in sorted(by_date.keys())]
        if len(ordered) >= 2:
            prev, curr = ordered[-2], ordered[-1]
            delta_lbs = round(curr["weightLbs"] - prev["weightLbs"], 1)
            delta_reps = curr["reps"] - prev["reps"]
            if curr["score"] > prev["score"]:
                status = "IMPROVING"
            elif curr["score"] < prev["score"]:
                status = "DECLINING"
            else:
                status = "STEADY"
        else:
            curr = ordered[-1]
            delta_lbs = 0.0
            delta_reps = 0
            status = "NEW"

        progress_list.append({
            "exerciseName": ex_name,
            "sessions": len(ordered),
            "latestDate": curr["date"],
            "latestWeightLbs": curr["weightLbs"],
            "latestReps": curr["reps"],
            "deltaLbs": delta_lbs,
            "deltaReps": delta_reps,
            "status": status,
        })

    progress_list.sort(key=lambda x: (x["status"] != "IMPROVING", -x["sessions"], x["exerciseName"]))

    for b in baselines:
        b["isBodyweight"] = bool(b["isBodyweight"])
        b["isTimeBased"] = bool(b["isTimeBased"])
        b["isBlacklisted"] = bool(b["isBlacklisted"])
    for al in alarms:
        al["enabled"] = bool(al["enabled"])

    return {
        "summary": {
            "totalWorkoutDays": len(workout_dates),
            "totalLoggedSets": len(real_logs),
            "totalVolumeLbs": round(total_volume),
            "cardioTargetSeconds": int(meta.get("cardioTargetSeconds", "600")),
            "improvingCount": sum(1 for p in progress_list if p["status"] == "IMPROVING"),
            "decliningCount": sum(1 for p in progress_list if p["status"] == "DECLINING"),
            "monthlyVolume": [{"month": k, "volume": round(v)} for k, v in sorted(weekly.items())],
        },
        "progress": progress_list,
        "baselines": baselines,
        "conflicts": conflicts,
        "alarms": alarms,
    }


@app.post("/api/rules/conflicts", dependencies=[Depends(verify_token)])
def add_conflict(pair: ConflictDto):
    if pair.exerciseA == pair.exerciseB:
        raise HTTPException(status_code=400, detail="Cannot pair an exercise with itself")
    a, b = sorted([pair.exerciseA, pair.exerciseB])
    with get_db() as conn:
        conn.execute("INSERT OR IGNORE INTO conflicts (exerciseA, exerciseB) VALUES (?, ?)", (a, b))
    return {"ok": True}


@app.delete("/api/rules/conflicts/{conflict_id}", dependencies=[Depends(verify_token)])
def delete_conflict(conflict_id: int):
    with get_db() as conn:
        conn.execute("DELETE FROM conflicts WHERE id = ?", (conflict_id,))
    return {"ok": True}


@app.patch("/api/baselines/{exercise_name}", dependencies=[Depends(verify_token)])
def patch_baseline(exercise_name: str, patch: BaselinePatch):
    with get_db() as conn:
        row = conn.execute("SELECT * FROM baselines WHERE exerciseName = ?", (exercise_name,)).fetchone()
        if not row:
            raise HTTPException(status_code=404, detail="Exercise not found")
        new_weight = patch.lastWeightLbs if patch.lastWeightLbs is not None else row["lastWeightLbs"]
        new_max = max(row["maxWeightLbs"], new_weight)
        new_reps = patch.targetReps if patch.targetReps is not None else row["targetReps"]
        new_bl = int(patch.isBlacklisted) if patch.isBlacklisted is not None else row["isBlacklisted"]
        new_skip = None if patch.clearSkip else (patch.skipUntilEpochDay if patch.skipUntilEpochDay is not None else row["skipUntilEpochDay"])
        conn.execute(
            "UPDATE baselines SET lastWeightLbs=?, maxWeightLbs=?, targetReps=?, isBlacklisted=?, skipUntilEpochDay=? WHERE exerciseName=?",
            (new_weight, new_max, new_reps, new_bl, new_skip, exercise_name),
        )
    return {"ok": True}


@app.post("/api/alarms", dependencies=[Depends(verify_token)])
def create_alarm(alarm: AlarmDto):
    with get_db() as conn:
        conn.execute(
            "INSERT INTO workout_alarms (hour, minute, daysCsv, label, enabled) VALUES (?, ?, ?, ?, ?)",
            (alarm.hour, alarm.minute, alarm.daysCsv, alarm.label, int(alarm.enabled)),
        )
    return {"ok": True}


@app.delete("/api/alarms/{alarm_id}", dependencies=[Depends(verify_token)])
def delete_alarm(alarm_id: int):
    with get_db() as conn:
        conn.execute("DELETE FROM workout_alarms WHERE id = ?", (alarm_id,))
    return {"ok": True}
