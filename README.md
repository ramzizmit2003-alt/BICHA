# BICHA · Android Chat App (Kotlin + Jetpack Compose + Supabase)

Built with the same project structure and GitHub Actions APK pipeline as `Takt-v3.6.5`, styled with the **Electric Violet Dark** palette:
- Foundation gradient: `#110D1D` -> `#4C1D95`
- Primary actions & active accents: `#7C3AED`
- Crisp minimalist glyphs & text: `#FAF8FF` / `#EDE9FE`

## Features
- Native Android chat app built with Kotlin & Jetpack Compose.
- Bilingual **Arabic (RTL) & English (LTR)** with live in-app switcher.
- Online messaging over the internet via **Supabase REST API** (`HttpURLConnection`, zero extra SDK dependencies).
- Automatic message polling every 3 seconds when online sync is enabled.
- Local offline storage (`SharedPreferences`) so rooms and messages work even before Supabase is connected.
- Rooms list, create/delete rooms, live search, copy message, like reactions, delete message, and theme modes (Dark / AMOLED / Light / System).

## 1. Set up Supabase
1. Create a project on [Supabase](https://supabase.com).
2. Open **SQL Editor** and run `supabase/schema.sql`.
3. Copy your **Project URL** and **anon / publishable key** from **Settings -> API**.
4. Open **BICHA -> Settings** on your phone, paste the URL & Key, enable **Online Sync**, and tap **Test Connection**.

## 2. Build the APK automatically on GitHub
1. Upload this folder's contents to a GitHub repository.
2. GitHub Actions (`.github/workflows/build.yml`) will automatically run unit tests and compile `BICHA-v1.0.0.apk`.
3. Download the APK from the **Actions** tab under **Artifacts**.

## Fixed Keystore (Consistent Updates)
1. In your GitHub repo go to **Settings -> Secrets and variables -> Actions**.
2. Click **New repository secret**.
3. Name: `DEBUG_KEYSTORE_BASE64`
4. Value: paste the contents of `DEBUG_KEYSTORE_BASE64.txt`.
Every future GitHub Actions build will sign the APK with the exact same key so updates install smoothly without uninstalling.
