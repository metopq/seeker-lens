# SeekerLens — Scan Before You Buy on Solana Seeker

**SeekerLens** is a native Android application built in **Kotlin & Jetpack Compose** for **Solana Seeker** (`Superteam Earn — Long Tail: Seeker Mobile Apps with CoinGecko Data`).

Before signing a swap on a long-tail Solana token, SeekerLens lets you point your phone camera at any token QR code, paste a Solana mint/DEX link, or tap a trending pool to get an instant **plain-language security verdict**, **holder & developer concentration breakdown**, **24h OHLCV sparkline**, **background price & liquidity alerts**, and **one-tap Solana Mobile Wallet Adapter (MWA) execution**.

---

## Installable Android APK

- **Latest APK (GitHub Release):** [`SeekerLens-v1.0.0.apk`](https://github.com/metopq/seeker-lens/releases/download/v1.0.0/SeekerLens-v1.0.0.apk) ([All Releases](https://github.com/metopq/seeker-lens/releases))
- **Demo Video (≤ 3 min):** [Watch SeekerLens Demo on YouTube](https://youtube.com/shorts/AIs5M-5aWII)

Install directly on a Seeker device, Android phone, or emulator via ADB:

```bash
adb install -r -g releases/SeekerLens-v1.0.0.apk
```

---

## Screenshots

<table>
  <tr>
    <td align="center">
      <img src="screenshots/scan_live.png" alt="Token Security Scan & Verdict" width="240" />
      <br /><sub><b>1. Scan Before You Buy & Verdict</b></sub>
    </td>
    <td align="center">
      <img src="screenshots/scan_details.png" alt="24h OHLCV Sparkline & Risk Breakdown" width="240" />
      <br /><sub><b>2. 24h OHLCV Sparkline & Risk Checks</b></sub>
    </td>
    <td align="center">
      <img src="screenshots/trending_pools.png" alt="Trending Solana DEX Pools" width="240" />
      <br /><sub><b>3. Trending Solana Long-Tail Pools</b></sub>
    </td>
    <td align="center">
      <img src="screenshots/wallet_connected.png" alt="MWA Connected Wallet & API Source Settings" width="240" />
      <br /><sub><b>4. MWA Wallet & Zero-Key Settings</b></sub>
    </td>
  </tr>
</table>

---

## How CoinGecko API is Used

SeekerLens uses **CoinGecko Onchain / GeckoTerminal API** as its core market, liquidity, and token security engine:

- **Token Metadata, Liquidity & Market Snapshot**
  `GET /networks/solana/tokens/{mint}?include=top_pools`
  Pulls spot USD price, 24h volume, total DEX reserves, market cap / FDV, and top Solana DEX pools (Raydium, Meteora, Orca, PumpSwap).
- **On-Chain Security & Holder Concentration**
  `GET /networks/solana/tokens/{mint}/info`
  Pulls `gt_score` & `gt_score_details`, `mint_authority`, `freeze_authority`, `is_honeypot`, `developer_holding_percentage`, total holder count, and `holders.distribution_percentage` (`top_10`, `11_20`, `21_40`, `rest`).
- **24h Pool Price Action (OHLCV)**
  `GET /networks/solana/pools/{pool_address}/ohlcv/hour?aggregate=1&limit=24`
  Drives the native Compose `Canvas` 24-hour price sparkline and 24h high/low range.
- **Trending Long-Tail Solana Discovery**
  `GET /networks/solana/trending_pools?include=base_token,dex&page=1`
  Powers the live Trending feed for one-tap mobile token inspection.
- **Background Price & Liquidity Watchlist**
  Android `WorkManager` (`PriceAlertWorker`) periodically polls CoinGecko token price & pool reserve levels to trigger deep-linked push notifications (`seekerlens://scan?mint=...`).

### API Key Security & Attribution

- **Zero API keys bundled in the APK or Git repo:** By default, SeekerLens runs out-of-the-box against the keyless GeckoTerminal v2 API, or routes through the included off-device backend proxy (`backend/node-proxy/server.mjs` or `backend/cloudflare-worker/worker.js`) where `COINGECKO_API_KEY` stays strictly server-side. Users can also supply a personal runtime Demo/Pro key in **Wallet & Settings**.
- **Official CoinGecko Attribution:** Every screen displaying market, pool, chart, or alert data includes a visible attribution footer (`Data provided by CoinGecko` / `On-chain via GeckoTerminal`) linking to `https://www.coingecko.com/en/api`.

---

## How Solana Mobile is Used

SeekerLens is built natively on top of the official **`solana-mobile/solana-kotlin-compose-scaffold`** using Kotlin & Jetpack Compose:

- **Mobile Wallet Adapter (`com.solanamobile:mobile-wallet-adapter-clientlib-ktx:2.0.0`):**
  - Connects to Seeker Seed Vault, Phantom, Solflare, or `fakewallet` via `MobileWalletAdapter.connect(ActivityResultSender)` and persists session tokens (`PersistenceUseCase`).
  - Signs and broadcasts **Jupiter Swap API v1** transactions (`lite-api.jup.ag/swap/v1/quote` + `/swap/v1/swap`) via `signAndSendTransactions`.
  - Stamps an immutable **On-Chain Security Audit Memo** (`MemoTransactionUseCase` with Solana Memo Program `MemoSq4gqABAXKb96qnH8TysNcWxMyWCqXgDLGmfcHr`) recording the token symbol, mint, safety verdict, and score directly via MWA `signAndSendTransactions`.
  - Supports detached message verification (`signMessagesDetached`), Mainnet-Beta / Devnet cluster switching, and Devnet SOL airdrops (`RequestAirdropUseCase`).
- **Solana Primitives & RPC (`web3-solana` & `rpc-core`):**
  - Uses `SolanaPublicKey`, `Transaction`, `Message.Builder`, and `Rpc20Driver` with Ktor for `getBalance`, `getLatestBlockhash`, `requestAirdrop`, and `getSignatureStatuses`.
- **Native Seeker Mobile Hardware Features:**
  - **CameraX + ML Kit Barcode Scanner (`QrScannerModal`):** Live back-camera scanner with haptic feedback that extracts Solana Base58 mints from raw QR codes, `solana:` Solana Pay URIs, Jupiter/DexScreener/Birdeye URLs, and `seekerlens://` deep links.
  - **WorkManager + Android Push Notifications:** Background price-target and DEX liquidity-drop alerts with tap-to-scan deep links.

---

## Setup & Installation

### 1. Prerequisites
- **JDK 17** (`JAVA_HOME`)
- **Android SDK** (`compileSdk 34`, `build-tools 34.0.0`, `platform-tools`)
- An Android device (Solana Seeker) or Android emulator with an MWA-compatible wallet (e.g., Phantom, Solflare, or Solana Mobile's `fakewallet`).

### 2. Environment Configuration
Copy `.env.example` to `.env` if deploying the off-device CoinGecko proxy:

```bash
cp .env.example .env
```

Never place real API keys in Gradle files or Android resources.

### 3. Build & Run Tests Locally

```bash
# Run unit tests (Mint extractor & Safety analyzer)
./gradlew testDebugUnitTest

# Build installable debug APK
./gradlew assembleDebug
```

The compiled APK is output to `app/build/outputs/apk/debug/app-debug.apk` (also mirrored at `releases/SeekerLens-v1.0.0.apk`).

### 4. Optional: Run the Off-Device CoinGecko Proxy

To use a CoinGecko Demo or Pro API key without embedding it inside the APK:

```bash
COINGECKO_API_KEY=CG-your-key COINGECKO_API_TIER=demo node backend/node-proxy/server.mjs
```

Then open **Wallet** -> **CoinGecko Data Source** -> select **CoinGecko Proxy Server** and enter `http://10.0.2.2:8787` (emulator) or your deployed Cloudflare Worker URL (`backend/cloudflare-worker/worker.js`).

---

## Project Origin & Hackathon Scope

Built specifically for the **Long Tail: Seeker Mobile Apps with CoinGecko Data** hackathon track (December 2026) starting from the official `solana-mobile/solana-kotlin-compose-scaffold` template. All SeekerLens domain models, CoinGecko/GeckoTerminal client, safety scoring engine, CameraX + ML Kit QR scanner, OHLCV sparkline canvas, WorkManager alert worker, Jupiter swap integration, MWA audit memo flow, and off-device proxy backend were created new for this submission.
