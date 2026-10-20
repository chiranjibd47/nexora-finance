# Nexora Finance — Local Ollama AI Assistant Guide (Nexi)

This guide explains how to configure, run, and verify the **Nexi AI Financial Assistant** using a local **Ollama** instance running on your development laptop with an NVIDIA RTX 3050 GPU (6 GB VRAM).

---

## 1. Quick Overview

* **Zero Cloud Costs / 100% Private**: All prompts and financial context remain on your local machine. No OpenAI, Anthropic, or external API keys are used.
* **Deterministic Financial Grounding**: Nexi queries your local Room database first to compute exact balances, monthly expenses, category spending, active budget limits, and savings rates using integer minor units (`Money`). The model never fabricates numbers.
* **GPU VRAM Protection**: Ollama models are **never** kept loaded indefinitely.
  * **On Idle**: After **3 minutes** of inactivity (configurable in Settings), Nexi sends an unload signal (`keep_alive: 0`) to free GPU VRAM back to 0 MB.
  * **On Demand**: When you send a message, the model wakes up, answers, and restarts the idle timer.
  * **Manual Unload**: A dedicated **"Unload Model from GPU VRAM Now"** button is available in Settings and in the Assistant screen top bar.

---

## 2. Ollama Installation & Model Download

### A. Install Ollama
Download and install Ollama from [ollama.com](https://ollama.com/download) on your development laptop.

### B. Pull Recommended Model
For an **NVIDIA RTX 3050 (6 GB VRAM)**, the optimal models are:
```bash
# Recommended: Excellent reasoning, fits comfortably within 5 GB VRAM
ollama pull qwen2.5:7b

# Lightweight alternative (Ultra-fast, uses ~2.5 GB VRAM):
ollama pull llama3.2:3b
```

---

## 3. Network Configuration for Android

### A. When Running on Android Studio Emulator
The Android emulator automatically maps `10.0.2.2` to the host machine's `127.0.0.1`.
* **Endpoint URL**: `http://10.0.2.2:11434` (Default in Nexora Finance)
* No firewall changes needed.

### B. When Running on a Physical Android Phone
Your phone and laptop must be on the same local Wi-Fi network.
1. Allow Ollama to listen on your local network:
   * **Windows**: Set environment variable `OLLAMA_HOST=0.0.0.0` in System Environment Variables or in PowerShell:
     ```powershell
     $env:OLLAMA_HOST="0.0.0.0"
     ollama serve
     ```
   * **Linux/macOS**:
     ```bash
     OLLAMA_HOST=0.0.0.0 ollama serve
     ```
2. Find your laptop's local IP address (`ipconfig` on Windows or `ip addr` on Linux, e.g. `192.168.1.15`).
3. In Nexora Finance:
   * Go to **Settings** $\rightarrow$ **AI Financial Assistant (Nexi)** $\rightarrow$ **Configure AI**.
   * Set **Ollama Base URL** to `http://192.168.1.15:11434`.
   * Tap **Test Connection**.

---

## 4. How the Idle Auto-Sleep Lifecycle Works

```text
[User opens App]
       │
       ▼ (Model stays sleeping — 0 MB VRAM)
[User sends message to Nexi]
       │
       ▼
[Model loads into RTX 3050 VRAM (~4.2 GB)]
       │
       ▼
[Nexi responds with grounded financial facts + Compose Card]
       │
       ▼
[Idle Countdown Timer Starts (Default: 180s / 3m)]
       │
 ┌─────┴────────────────────────────────┐
 │ User sends another message before 3m?│
 └─────┬────────────────────────────────┘
       ├─► YES: Timer resets immediately. Model remains hot in VRAM.
       │
       └─► NO (3 minutes elapsed):
                ▼
           [Nexi sends unload signal: keep_alive: 0]
                ▼
           [Ollama releases GPU VRAM → 0 MB VRAM used]
                ▼
           [Assistant enters SLEEPING state]
```

---

## 5. Verifying VRAM Release

You can verify that GPU memory is released using three independent methods:

### Method 1: Host Python Script (Provided in repo)
Run from terminal on your laptop:
```bash
python3 scripts/ollama_manager.py status
```
* **When Active**: Shows active model name and exact MB of VRAM consumed.
* **When Idle (Sleeping)**: Shows `Model VRAM Residency: 0 MB (All models sleeping)`.

To force an immediate unload from the terminal:
```bash
python3 scripts/ollama_manager.py unload
```

### Method 2: NVIDIA System Management Interface
Run in terminal / PowerShell:
```bash
nvidia-smi
```
Check the **Processes** section: when unloaded, `ollama_llama_server.exe` will not be holding VRAM.

### Method 3: Direct Ollama API
```bash
curl http://localhost:11434/api/ps
```
* Returns `{"models": []}` when all models are unloaded.

---

## 6. Supported Conversational Queries

Nexi understands questions and attaches interactive visual cards:
* *"Hey Nexi, how am I doing financially?"* $\rightarrow$ General cash flow, income, expenses, and savings rate.
* *"How much did I spend this month?"* $\rightarrow$ Monthly overview card with category highlights.
* *"How much did I spend on food?"* $\rightarrow$ Category breakdown.
* *"Can I afford to buy a ₹15,000 monitor?"* $\rightarrow$ Affordability card checking liquid balances and monthly cash flow surplus.
* *"Am I within my budgets?"* $\rightarrow$ Category budget progress bars and over-budget alerts.
* *"How are my savings goals progressing?"* $\rightarrow$ Goal completion percentages and target dates.
* *"Where does most of my money go?"* $\rightarrow$ Top 5 expense merchants leaderboard.
* *"Show my recent transactions"* $\rightarrow$ Latest transactions list.

