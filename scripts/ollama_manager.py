#!/usr/bin/env python3
"""
Nexora Finance — Host Ollama Lifecycle Manager & VRAM Monitor
Designed for developer laptops with dedicated NVIDIA GPUs (e.g. RTX 3050 6GB VRAM).

Usage:
  python3 scripts/ollama_manager.py status     # Check loaded models & GPU VRAM usage
  python3 scripts/ollama_manager.py unload     # Immediately unload all models from VRAM
  python3 scripts/ollama_manager.py watch      # Background watchdog to enforce idle unload
"""

import sys
import json
import time
import urllib.request
import urllib.error

OLLAMA_HOST = "http://localhost:11434"

def get_running_models(host=OLLAMA_HOST):
    try:
        req = urllib.request.Request(f"{host}/api/ps")
        with urllib.request.urlopen(req, timeout=3) as response:
            data = json.loads(response.read().decode())
            return data.get("models", [])
    except Exception as e:
        print(f"[!] Cannot connect to Ollama at {host}: {e}")
        return None

def unload_model(model_name, host=OLLAMA_HOST):
    try:
        url = f"{host}/api/generate"
        payload = json.dumps({"model": model_name, "prompt": "", "keep_alive": 0}).encode()
        req = urllib.request.Request(url, data=payload, headers={"Content-Type": "application/json"})
        with urllib.request.urlopen(req, timeout=5) as response:
            if response.status == 200:
                print(f"[✓] Successfully unloaded '{model_name}' from GPU VRAM.")
                return True
    except Exception as e:
        print(f"[!] Failed to unload '{model_name}': {e}")
    return False

def show_status():
    print("=" * 60)
    print("  NEXORA FINANCE — OLLAMA GPU VRAM STATUS")
    print("=" * 60)
    models = get_running_models()
    if models is None:
        print("Status: OFFLINE (Ollama server is not running on localhost:11434)")
        print("\nTo start Ollama, run: ollama serve")
        return

    if not models:
        print("Status: ONLINE | Model VRAM Residency: 0 MB (All models sleeping)")
        print("Your GPU VRAM is completely free.")
    else:
        print(f"Status: ONLINE | Active Models in VRAM: {len(models)}")
        for m in models:
            name = m.get("name", "unknown")
            vram_mb = m.get("size_vram", 0) / (1024 * 1024)
            expires = m.get("expires_at", "N/A")
            print(f"  • Model: {name:<20} | VRAM: {vram_mb:>7.1f} MB | Expires: {expires}")
    print("=" * 60)

def unload_all(model_arg=None):
    models = get_running_models()
    if not models:
        print("[i] No models currently loaded in VRAM.")
        return
    for m in models:
        name = m.get("name")
        if model_arg is None or model_arg in name:
            unload_model(name)

def watch_idle(idle_timeout_seconds=180):
    print(f"[*] Starting Nexora Ollama Watchdog (Idle timeout: {idle_timeout_seconds}s)...")
    print("Press Ctrl+C to stop.")
    last_active_time = time.time()
    was_loaded = False

    while True:
        try:
            models = get_running_models()
            if models:
                if not was_loaded:
                    print(f"[{time.strftime('%X')}] Model loaded in GPU VRAM.")
                    was_loaded = True
                last_active_time = time.time()
            else:
                was_loaded = False

            # Check if idle timeout elapsed
            elapsed = time.time() - last_active_time
            if was_loaded and elapsed > idle_timeout_seconds:
                print(f"[{time.strftime('%X')}] Idle timeout of {idle_timeout_seconds}s reached. Unloading...")
                unload_all()
                was_loaded = False

            time.sleep(5)
        except KeyboardInterrupt:
            print("\n[!] Watchdog stopped.")
            break
        except Exception as e:
            time.sleep(5)

if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else "status"
    if cmd == "status":
        show_status()
    elif cmd == "unload":
        model_name = sys.argv[2] if len(sys.argv) > 2 else None
        unload_all(model_name)
    elif cmd == "watch":
        timeout = int(sys.argv[2]) if len(sys.argv) > 2 else 180
        watch_idle(timeout)
    else:
        print("Usage: python3 scripts/ollama_manager.py [status|unload|watch]")

