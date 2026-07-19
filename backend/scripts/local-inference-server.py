#!/usr/bin/env python3
"""LoongArch-friendly lightweight inference HTTP adapter.

Runs with the Python standard library. When an ONNX model integration is added, keep the
same /health and /classify contract so the Java backend does not depend on native libraries.
"""
import json
import os
import platform
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

MODEL_PATH = os.getenv("AIFIX_ONNX_MODEL", "")
CLASSIFIER_MODEL_PATH = os.getenv("AIFIX_CLASSIFIER_MODEL", "")
MAX_BODY_BYTES = int(os.getenv("AIFIX_LOCAL_INFERENCE_MAX_BODY_BYTES", "1048576"))
SESSION = None
ORT_VERSION = None
CLASSIFIER_RULES = None
if MODEL_PATH:
    try:
        import onnxruntime as ort
        ORT_VERSION = ort.__version__
        SESSION = ort.InferenceSession(MODEL_PATH, providers=["CPUExecutionProvider"])
    except Exception:
        SESSION = None

if CLASSIFIER_MODEL_PATH:
    try:
        with open(CLASSIFIER_MODEL_PATH, "r", encoding="utf-8") as model_file:
            candidate = json.load(model_file)
        rows = candidate.get("labels") if isinstance(candidate, dict) else candidate
        if isinstance(rows, list):
            CLASSIFIER_RULES = [
                (str(row["label"]), tuple(str(item) for item in row.get("keywords", [])), float(row.get("confidence", 0.8)))
                for row in rows if isinstance(row, dict) and row.get("label") and row.get("keywords")
            ]
    except Exception:
        CLASSIFIER_RULES = None


def classify(text: str):
    rules = CLASSIFIER_RULES or [
        ("MECHANICAL_VIBRATION", ("振动", "异响", "轴承", "偏心"), 0.78),
        ("THERMAL", ("温升", "过热", "高温", "散热"), 0.78),
        ("FLUID_SYSTEM", ("漏油", "泄漏", "压力", "流量"), 0.78),
        ("ELECTRICAL", ("短路", "断路", "电流", "电压", "跳闸"), 0.78),
        ("PREVENTIVE_MAINTENANCE", ("保养", "巡检", "润滑", "清洁"), 0.78),
    ]
    for label, keywords, confidence in rules:
        matched = [item for item in keywords if item in text]
        if matched:
            return {"label": label, "confidence": confidence, "keywords": matched, "mode": "LOCAL_CONFIG_MODEL" if CLASSIFIER_RULES else "LOCAL_RULE_ENGINE"}
    return {"label": "GENERAL_MAINTENANCE", "confidence": 0.60, "keywords": [], "mode": "LOCAL_CONFIG_MODEL" if CLASSIFIER_RULES else "LOCAL_RULE_ENGINE"}


def threshold_anomaly(payload):
    try:
        value = float(payload.get("value", 0))
        minimum = None if payload.get("min") in (None, "") else float(payload["min"])
        maximum = None if payload.get("max") in (None, "") else float(payload["max"])
    except (TypeError, ValueError):
        return {"error": "value/min/max must be numeric"}, 400
    anomaly = (minimum is not None and value < minimum) or (maximum is not None and value > maximum)
    severity = 0.0
    if minimum is not None and value < minimum:
        severity = min(1.0, (minimum - value) / max(abs(minimum), 1.0))
    if maximum is not None and value > maximum:
        severity = max(severity, min(1.0, (value - maximum) / max(abs(maximum), 1.0)))
    return {"anomaly": anomaly, "severity": round(severity, 3), "label": "OUT_OF_RANGE" if anomaly else "NORMAL", "mode": "LOCAL_RULE_ANOMALY"}, 200


class Handler(BaseHTTPRequestHandler):
    def send_json(self, status, payload):
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        if self.path == "/health":
            self.send_json(200, {"status": "UP", "architecture": platform.machine(), "mode": "ONNX_RUNTIME" if SESSION else ("LOCAL_CONFIG_MODEL" if CLASSIFIER_RULES else "LOCAL_RULE_ENGINE"), "modelLoaded": SESSION is not None, "classifierModelLoaded": bool(CLASSIFIER_RULES), "onnxRuntimeVersion": ORT_VERSION})
        else:
            self.send_json(404, {"error": "not found"})

    def do_POST(self):
        length = int(self.headers.get("Content-Length", "0"))
        if length < 0 or length > MAX_BODY_BYTES:
            self.send_json(413, {"error": "request body too large"})
            return
        try:
            payload = json.loads(self.rfile.read(length) or b"{}")
        except json.JSONDecodeError:
            self.send_json(400, {"error": "invalid json"})
            return
        if self.path == "/classify":
            self.send_json(200, classify(str(payload.get("text", ""))))
        elif self.path == "/anomaly":
            features = payload.get("features") or []
            if SESSION and features:
                try:
                    import numpy as np
                    input_name = SESSION.get_inputs()[0].name
                    output = SESSION.run(None, {input_name: np.asarray([features], dtype=np.float32)})[0]
                    score = float(np.asarray(output).reshape(-1)[0])
                    self.send_json(200, {"anomaly": score >= 0.5, "score": score, "mode": "ONNX_RUNTIME"})
                except Exception:
                    self.send_json(500, {"error": "onnx inference failed"})
            else:
                result, status = threshold_anomaly(payload)
                self.send_json(status, result)
        else:
            self.send_json(404, {"error": "not found"})

    def log_message(self, fmt, *args):
        return


if __name__ == "__main__":
    port = int(os.getenv("AIFIX_LOCAL_INFERENCE_PORT", "8091"))
    bind = os.getenv("AIFIX_LOCAL_INFERENCE_BIND", "127.0.0.1")
    ThreadingHTTPServer((bind, port), Handler).serve_forever()
