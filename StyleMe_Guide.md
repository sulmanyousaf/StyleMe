# StyleMe - Complete Setup & Usage Guide

## Table of Contents
1. [App Setup](#1-app-setup)
2. [Colab Server Setup](#2-colab-server-setup)
3. [ngrok Setup](#3-ngrok-setup)
4. [Daily Usage Flow](#4-daily-usage-flow)
5. [Limits & Quotas](#5-limits--quotas)
6. [Account Rotation Hacks](#6-account-rotation-hacks)
7. [Troubleshooting](#7-troubleshooting)
8. [App Features](#8-app-features)
9. [Model Architecture](#9-model-architecture)
10. [FAQ](#10-faq)

---

## 1. App Setup

### Install APK
1. Transfer `StyleMe-v4.3-debug.apk` to your phone
2. Open the APK file → Allow "Install from unknown sources" if prompted
3. Tap **Install**

### First Launch
1. App opens the **Server Setup** screen
2. Two options:
   - **Enter Colab URL** → Paste ngrok URL → Tap Connect → Auto-navigates to Home
   - **Skip** → Go to Home with HuggingFace Spaces only (limited free quota)

### Re-Launch
- App remembers your last saved URL
- Pings it automatically on startup
- If valid → goes straight to Home
- If invalid → shows Server Setup screen again

---

## 2. Colab Server Setup

### One-Time Preparation
1. Go to [colab.research.google.com](https://colab.research.google.com)
2. File → Upload Notebook → Select `StyleMe_Server.ipynb`
3. The notebook is now saved in your Google Drive

### Each Session (How to Start)
1. Open the notebook in Colab
2. **Runtime** → **Change runtime type** → Select **T4 GPU** → Save
3. **Cell 2**: Paste your ngrok auth token in the `NGROK_AUTH_TOKEN` field
   - Get token from: https://dashboard.ngrok.com/get-started/your-authtoken
4. Click **Runtime** → **Run All** (or press Ctrl+F9)
5. Wait **3-5 minutes** for dependencies to install and model to load
6. **Cell 5** will display your server URL:
   ```
   ============================================================
     STYLEME SERVER URL:
     https://xxxx-xx-xxx.ngrok-free.app
   ============================================================
   ```
7. **Copy this URL** → paste into StyleMe app → Tap Connect

### Important
- Keep the Colab tab **open** while using the app
- You can switch to other tabs/apps on your phone — Colab runs on Google's servers
- Closing the Colab tab will eventually kill the session (after ~90 min idle timeout)

---

## 3. ngrok Setup

### Sign Up (One Time)
1. Go to https://ngrok.com
2. Sign up with Google or email (free)
3. Go to Dashboard → **Your Authtoken**
4. Copy the token (looks like: `2abc1DEF2GhI3jK4LmNoPqRsT_5uVwXyZ6AbCdEfGhIjKlMn`)

### Token Details
- **Never expires** — permanent for your account
- **One token per account** — reuse it every session
- **Free tier limits** apply (see Limits section below)

### If You Hit ngrok Limits
1. Create a 2nd ngrok account (different email)
2. Get 2nd auth token
3. Alternate between accounts when bandwidth is exhausted

---

## 4. Daily Usage Flow

```
START
  |
  +-- Open StyleMe app
  |
  +-- App auto-checks saved URL
  |   +-- Valid --> Home screen (green "Verified")
  |   +-- Invalid --> Server Setup screen
  |       +-- Enter new URL --> Connect
  |       +-- OR tap "Skip" --> Home (HF Spaces only)
  |
  +-- On Home: Tap "Start Virtual Try-On"
  |
  +-- Step 1: Take/Upload body photo
  |
  +-- Step 2: Take/Upload cloth photo
  |
  +-- Step 3: Select gender --> Pick garment design
  |   +-- Men: Kurta, Kameez, T-Shirt, Shalwar Kameez, Waistcoat,
  |   |        Sherwani, Polo, Panjabi, Trousers, Shalwar
  |   +-- Women: Kurti, Saree, Lehenga, Salwar Kameez, Anarkali,
  |              Gown, Shirt, Frock, Palazzo Pants, Shorts
  |
  +-- Step 4: AI generates result
  |   +-- Loading messages show progress
  |   +-- CatV2TON (Colab) --> ~15-30 seconds
  |   +-- If fails --> IDM-VTON (HF Space) --> ~30-60 seconds
  |   +-- If fails --> CatVTON (HF Space) --> ~30-60 seconds
  |
  +-- Step 5: View result
  |   +-- Save to gallery
  |   +-- Share
  |   +-- Try again with different garment
  |
  +-- Optional: Tap "Check Status" on Home to verify server
```

---

## 5. Limits & Quotas

### Google Colab (Free Tier)

| Resource | Limit |
|----------|-------|
| GPU | T4 (16 GB VRAM) |
| Session duration | **5-12 hours** (variable, NOT guaranteed) |
| Daily GPU quota | ~12 hours total per Google account |
| Idle timeout | ~90 minutes (if no activity in tab) |
| RAM | ~12.7 GB |
| Disk | ~78 GB |

**Key facts:**
- Session time varies — Google shows estimate in Resources panel (e.g. "may last up to 5 hours 20 minutes")
- After heavy usage, Google may throttle GPU access (few hours to 24 hours max)
- **Never permanently banned** — throttling is always temporary
- Colab runs on Google's servers, NOT your phone/PC
- Phone just controls it via browser — WiFi loss on phone doesn't kill session
- Google needs browser heartbeat every ~90 minutes

### ngrok (Free Tier)

| Resource | Limit |
|----------|-------|
| Auth token | **Permanent** (never expires) |
| Tunnels | 3 simultaneous |
| Bandwidth | 1 GB/month |
| URL | Random (changes on restart) |
| Idle timeout | ~1 hour without traffic |

**1 GB bandwidth = ~650 try-ons per month** (each try-on uses ~1.5 MB)

### HuggingFace Spaces (Free Tier)

| Resource | Limit |
|----------|-------|
| ZeroGPU usage | ~2-5 minutes per day |
| Spaces available | CatVTON + IDM-VTON |
| Speed | Slower than Colab |
| Login required | No (public spaces work without auth) |

**Key facts:**
- HF quota is per-day and resets daily at midnight UTC
- No way for app to know how much quota remains
- If quota exhausted → try-on fails → app shows error
- Used as fallback only when Colab is unavailable

---

## 6. Account Rotation Hacks

### Strategy A: 2 Google Accounts = Always Available

```
Day 1: Account A --> ~5-12 hours --> Gets throttled
Day 2: Account B --> ~5-12 hours --> Gets throttled
Day 3: Account A --> Throttle lifted --> Use again
Day 4: Account B --> Throttle lifted --> Use again
```

### Setup for Rotation

1. **Account A** (your personal Gmail):
   - Upload `StyleMe_Server.ipynb` to this account's Colab
   - Set up ngrok token in Cell 2

2. **Account B** (create a new Gmail):
   - Upload same `StyleMe_Server.ipynb` to this account's Colab
   - Set up same ngrok token in Cell 2 (token is reusable across Google accounts)

### When Account A Gets Throttled
1. Log into Account B in browser
2. Open notebook → Runtime → Run All
3. Copy new ngrok URL
4. Open StyleMe app → Home → "Manage Server" → Paste URL → Connect
5. Continue using

### Strategy B: 2 ngrok Accounts (if bandwidth hit)

- Same token works on both Google accounts
- If you hit 1 GB/month bandwidth:
  1. Create 2nd ngrok account with different email
  2. Alternate tokens in Cell 2 when switching accounts

### Strategy C: Maximum Reliability (All Options)

| # | Provider | Model | Account | Speed |
|---|----------|-------|---------|-------|
| 1 | Colab | CatV2TON | Google Account A | ~15-30s |
| 2 | Colab | CatV2TON | Google Account B | ~15-30s |
| 3 | HF Space | CatVTON | Free (no login) | ~30-60s |
| 4 | HF Space | IDM-VTON | Free (no login) | ~30-60s |

**App auto-tries in order:** Colab A → HF CatVTON → HF IDM-VTON
**Manual fallback:** If Colab A throttled, paste Colab B URL into app

---

## 7. Troubleshooting

### "Server not responding"
- **Cause:** Colab session ended or ngrok tunnel died
- **Fix:** Go to Colab → Re-run all cells → Copy new URL → Paste in app

### "All AI services unavailable"
- **Cause:** Both Colab and HF Spaces failed
- **Fix:**
  1. Check Colab is running (URL still active)
  2. If Colab dead → restart it
  3. If HF quota exhausted → wait for daily reset (midnight UTC)

### "CatV2TON failed" in loading screen
- **Cause:** Model hit an error on specific image
- **Fix:** App auto-falls back to HF Spaces. Just wait for result.

### App stuck on "generating your look"
- **Cause:** 90-second timeout per provider
- **Fix:** Wait up to 4.5 minutes (3 providers x 90s each). If nothing, force-close app and retry.

### ngrok "tunnel already running" error
- **Cause:** Previous tunnel not closed
- **Fix:** Restart Cell 5, or restart entire Colab session

### Skip button not working
- **Fixed in v4.3** — Update your APK

### "You currently have zero compute units available"
- **Cause:** Google throttled your GPU quota
- **Fix:** Wait a few hours OR switch to Account B OR use "Skip" (HF Spaces only)

---

## 8. App Features

### Home Screen
- **Server Status Card:**
  - Green "Verified" = Colab connected (unlimited try-ons)
  - Yellow "HF Spaces Only" = Limited daily quota
  - Red "Not Connected" = No server, tap Manage Server
- **"Check Status"** button: Manual one-time ping to verify server
- **"Manage Server"** button: Opens Server Setup to change URL

### Garment Designs
- **10 Men's designs** with cloth type mapping:

  | Design | Cloth Type |
  |--------|-----------|
  | Kurta | overall |
  | Kameez | upper |
  | T-Shirt | upper |
  | Shalwar Kameez | overall |
  | Waistcoat | outer |
  | Sherwani | overall |
  | Polo Shirt | upper |
  | Panjabi | upper |
  | Trousers | lower |
  | Shalwar | lower |

- **10 Women's designs** with cloth type mapping:

  | Design | Cloth Type |
  |--------|-----------|
  | Kurti | upper |
  | Saree | overall |
  | Lehenga | overall |
  | Salwar Kameez | overall |
  | Anarkali | overall |
  | Gown | overall |
  | Shirt | upper |
  | Frock | overall |
  | Palazzo Pants | lower |
  | Shorts | lower |

### Gallery
- All generated results saved automatically
- View, share, or delete past try-ons

---

## 9. Model Architecture

### Priority Chain

```
User taps "Generate"
        |
        v
  Have Colab URL? ---Yes---> CatV2TON (Colab)
        |                   ~15-30s, best quality
        No
        |
        v
  Try CatVTON (HF Space)
  ~30-60s, limited quota
        |
        v
  Try IDM-VTON (HF Space)
  ~30-60s, limited quota
        |
        v
  Show Error: "All AI services unavailable"
```

### Why CatV2TON is Primary
- **Newest model** from zhengchong
- **Best quality** virtual try-on results
- **Handles cloth types**: upper, lower, overall, inner, outer
- Runs on **your Colab GPU** (dedicated, no queue)

### Why Not All 3 Models in One Colab?
- T4 GPU = 16 GB VRAM
- CatV2TON alone needs ~6 GB
- All 3 would need ~20 GB (exceeds T4 capacity)
- Better design: 1 model on Colab + 2 on HF Spaces (each has own GPU)

---

## 10. FAQ

**Q: Do I need to run Colab every day?**
A: Yes. Each session lasts 5-12 hours. After it ends, restart it.

**Q: Can I run Colab on my phone?**
A: Yes! Open colab.research.google.com in your phone browser. The computation runs on Google's servers, not your phone.

**Q: If my phone loses WiFi, does Colab stop?**
A: No. Colab runs on Google's servers. Your phone just controls it. If you reconnect within 90 minutes, the session stays alive.

**Q: Will Google permanently ban my account?**
A: No. GPU throttling is always temporary (few hours to 24 hours). Your account is never permanently banned.

**Q: Can I use the same notebook on different Google accounts?**
A: Yes. The notebook is just a file. Upload it to any Google account.

**Q: How many try-ons per day?**
A: With Colab active: unlimited (until session ends, ~5-12h). With HF only: ~2-5 minutes of GPU time per day (maybe 5-10 try-ons).

**Q: Does the ngrok URL stay the same?**
A: No. Free ngrok gives a random URL each time. You must paste the new URL into the app each session.

**Q: Can I have multiple Colab tabs running?**
A: Google allows only 1 active GPU session per account at a time. Use different accounts for multiple sessions.

**Q: What phone/Android version is needed?**
A: Android 8.0 (API 26) or higher. Camera support required for photo capture.

**Q: What if both Google accounts are throttled?**
A: Use "Skip" mode (HF Spaces). HF resets daily at midnight UTC. By next day, at least one Google account will be free.

---

## Quick Reference Card

```
+----------------------------------------------+
|           STYLEME QUICK START                 |
+----------------------------------------------+
|                                               |
|  1. Open Colab notebook                       |
|  2. Runtime -> T4 GPU -> Run All              |
|  3. Paste ngrok token in Cell 2               |
|  4. Copy URL from Cell 5                      |
|  5. Open StyleMe app                          |
|  6. Paste URL -> Connect                      |
|  7. Photo -> Cloth -> Design -> Generate      |
|                                               |
|  SESSION LASTS: 5-12 hours                    |
|  TRY-ON SPEED: 15-30 seconds                  |
|  MONTHLY CAPACITY: ~650 try-ons (ngrok)       |
|                                               |
|  ROTATION: 2 Google accounts = always on      |
|                                               |
|  LINKS:                                       |
|  - Colab: colab.research.google.com           |
|  - ngrok: ngrok.com                           |
|  - HF CatVTON: zhengchong-catvton.hf.space   |
|  - HF IDM-VTON: yisol-idm-vton.hf.space      |
|                                               |
+----------------------------------------------+
```
