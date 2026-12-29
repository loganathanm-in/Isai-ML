# Isai ML + Isai ML Admin — Complete Live Setup Guide (₹0 Free Tier)

Your APKs are **already built, release-signed, and pre-wired** with your Firebase, Cloudinary, and EmailJS credentials! Follow these 3 quick steps to go 100% live.

## Verified Configuration Already Built Into Both APKs
- **User App:** `IsaiML.apk` (`com.innovationhacks.pulseml`, `v1.12`, Build `#48`, `83.55 MB`)
- **Admin App:** `IsaiML_Admin.apk` (`com.innovationhacks.pulseml.admin`, `v1.0.0`, Build `#1`, `12.50 MB`)
- **Release Signing Fingerprints (identical across both APKs):**
  - **SHA-1:** `3E:F9:9B:2B:32:30:CF:DC:F9:B8:E4:87:B3:62:E0:3A:61:8D:5D:1A`
  - **SHA-256:** `90:B0:79:94:C6:D6:4D:2C:99:9A:D1:F9:F1:A3:F6:49:A0:58:A4:08:F0:35:1C:43:07:C9:49:6B:BA:A9:27:52`
- **Firebase Project:** `music-app-3acbb` (Spark Free Plan)
- **Strict 2-UID `superadmin` Allowlist (ONLY these 2 accounts can access Admin):**
  1. `DOYb4r6E9bVwa4Ve4S1g0I0sTB62` — `lokesh152005@gmail.com` (Lokesh M)
  2. `5yhp1U1ODVPQBEpyNDUGDjt0jmT2` — `loganathan082008@gmail.com` (Loganathan — confirm spelling!)
- **Cloudinary Unsigned Uploads:** Cloud Name `sfbgd9yx` · Unsigned Preset `pulseml_unsigned` (folder `pulseml_admin`)
- **EmailJS Free OTP:** Template ID `template_on7qyf6` · Public Key `4__VVmVwLLvBuFcMh` *(Private Key is intentionally NOT inside either APK!)*
- **Admin Vault Fallback PIN:** Asked after 3 failed fingerprint attempts (stored as SHA-256 hash only)
- **Deep-Link Domain:** `https://music.loganathanm.in` (custom scheme `isaiml://`)

---

## Step 1 — Publish Firestore Rules & Enable Auth (`music-app-3acbb`)
1. Open **Firebase Console → `music-app-3acbb` → Firestore Database → Rules**.
2. Paste the entire contents of **`firestore.rules`** from this folder and click **Publish**.
   - Emulator verified: **102 / 102 checks passed**.
3. Open **Authentication → Sign-in method** and ensure these 3 providers are **Enabled**:
   - **Email/Password**
   - **Google**
   - **Anonymous** *(allows listener telemetry, `devices`, `install_events`, and `api_health` safely)*
4. *(Recommended for Firebase native Google Sign-In / SHA-1 linking)* In **Project Settings → General → Add App → Android**:
   - Register `com.innovationhacks.pulseml` with the SHA-1 & SHA-256 above.
   - Register `com.innovationhacks.pulseml.admin` with the same SHA-1 & SHA-256.
5. *(Optional CLI deploy)* After running `firebase login`, deploy rules + indexes in one command:
   ```powershell
   firebase deploy --only firestore:rules,firestore:indexes --project music-app-3acbb
   ```

---

## Step 2 — EmailJS Security & Live Service ID (No Rebuild Needed!)
1. In **EmailJS Dashboard → Account → General**, click **Refresh Keys** to rotate the **Private Key** that appeared in your earlier screenshot.
2. Open **EmailJS → Email Services** and copy your **Service ID** (looks like `service_xxxxxxx`).
3. Install **`IsaiML_Admin.apk`** on your phone, unlock it, go to **Remote → EmailJS Service ID**, paste `service_xxxxxxx`, and tap **Save & Sync Flags**.
   - `IsaiML.apk` picks it up automatically on next open — **no APK rebuild required**.

---

## Step 3 — Deploy Deep-Link Website (`https://music.loganathanm.in`)
1. Deploy the standalone **`FINAL_OUTPUT/04_PULSEML_MUSIC/WEBSITE/`** folder to **Vercel** (contains `index.html`, `style.css`, `app.js`, `assets/`, `vercel.json`, and `.well-known/assetlinks.json`).
2. Attach custom domain **`music.loganathanm.in`**.
3. Upload **`IsaiML.apk`** as `IsaiML.apk` at the site root (or point `#apk-download-btn` to your GitHub Release download URL).
4. Verify `https://music.loganathanm.in/.well-known/assetlinks.json` returns valid JSON — shared `/song/<id>` and `/invite/<code>` links will open directly inside **Isai ML**!

---

## Note on GPL-3.0 Compliance
`Isai ML` builds on open-source **BitChord (GPL-3.0)**. Keep `LICENSE` and full modified source in `FINAL_OUTPUT/04_PULSEML_MUSIC/MOBILE_APP/PulseML_Android/` and share the corresponding modified source if distributing `IsaiML.apk` publicly.
