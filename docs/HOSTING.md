# Putting the MamaSignal server online (beginner guide)

When the server is online:

- The **facility app** (`/facility`) and the **district dashboard** (`/district`) open in any browser, on any computer or phone.
- Health workers' phones **sync from anywhere** with mobile data.
- **Red alerts are copied to facilities by SMS**, and missed confirmations are escalated automatically, even if the health worker's phone is off.

This guide uses **Render** (render.com). It runs the server straight from your GitHub project, gives it a secure `https://` address for free, and updates it every time you change the code on GitHub. You do not need to install anything on your Mac.

> **Real patient data: not yet.** Render's servers are outside Uganda (Frankfurt is the closest). Under Uganda's Data Protection and Privacy Act, 2019, storing health data abroad needs a data protection review, and the pilot needs ethics approval. Until both are done, use the online server **only with sample data**: the app's sample mothers and the server's `demo` command.

## What it costs

| Item | Price (December 2026) |
| --- | --- |
| Render account (Hobby workspace) | $0 |
| Web service, smallest paid size (0.5 CPU, 512 MB) | $7 a month |
| Disk for the database, 1 GB | $0.25 a month |
| **Total** | **about $7.25 a month**, charged by the second, so a few days of testing costs cents |

The free Render plan is **not** suitable: free services cannot keep a disk, so every restart would wipe all data, and they go to sleep when unused.

You need a bank card that works online (Visa or Mastercard).

---

## Part 1: Create the server (about 20 minutes)

### Step 1: Make a Render account
1. Go to **render.com** and click **Get Started**.
2. Choose **GitHub** to sign up. This links Render to your GitHub account.
3. Add your card when Render asks (Account settings → Billing).

### Step 2: Create the web service
1. In the Render dashboard click **+ New** → **Web Service**.
2. Under **Git Provider**, find your MamaSignal repository and click **Connect**. If you do not see it, click **Configure GitHub** and give Render access to that repository.
3. Fill in the form exactly like this:

| Box | What to type or choose |
| --- | --- |
| Name | `mamasignal-pilot` (this becomes part of the address) |
| Region | **Frankfurt (EU Central)** |
| Branch | `main` |
| Root Directory | `server` |
| Language / Runtime | **Node** |
| Build Command | `npm install` |
| Start Command | `npm start` |
| Instance type | the **$7/month** one (0.5 CPU, 512 MB) |

### Step 3: Add the disk (this is where the data lives)
1. Still on the form, click **Advanced**.
2. Click **Add Disk** and fill in:
   - Name: `data`
   - Mount Path: `/var/data`
   - Size: `1` GB
3. Still under Advanced, set **Health Check Path** to `/healthz`.

### Step 4: Add the settings ("environment variables")
Under **Environment Variables**, click **Add Environment Variable** for each row:

| Key | Value | What it does |
| --- | --- | --- |
| `NODE_VERSION` | `22` | Uses the same Node version the server was tested on |
| `DB_PATH` | `/var/data/mamasignal.db` | Keeps the database on the disk |
| `BACKUP_DIR` | `/var/data/backups` | Daily backup copies, kept 14 days |
| `EXPORT_SALT` | click **Generate** | Secret for the research export. Never change it during the study |
| `SMS_PROVIDER` | `log` | For now SMS are only written to the log, not sent (see Part 4) |
| `DISTRICT_ONCALL_PHONE` | e.g. `+256700000000` | Who gets escalations, once SMS is switched on |

### Step 5: Start it
1. Click **Deploy Web Service**.
2. Wait 2–5 minutes. The log scrolls. When you see `MamaSignal server on http://localhost:…` and the status turns green **Live**, it works.
3. At the top of the page you will see the address, like `https://mamasignal-pilot.onrender.com`. Click it: the MamaSignal home page opens. Try adding `/facility` and `/district` to the end.

---

## Part 2: Create the logins (the Shell)

Logins are created by typing short commands in Render's **Shell** (a text window into the server).

1. In your service, click **Shell** in the left menu.
2. Type a command, press **Enter**, and read the reply. If a command says `Cannot find module`, type `cd server` first, then repeat it.

**To try everything with sample data first**, type:
```
node src/cli.js demo
```
It prints sample facility PINs, a district login, and a **phone token**. Write them down.

**For the real pilot**, use these (replace the example words):

```
node src/cli.js add-district-user --username dho-buikwe --password "a long secret password"
node src/cli.js add-facility --id f1 --name "Mukono HC IV" --phone +256700000001 --km 9 --pin 4821
node src/cli.js add-device --vht VHT-0412 --name "Joyce Akello" --parish Kituntu --phone +256700000010 --supervisor +256700000020
```

- `add-district-user`: a login for the district dashboard. The password must be at least 12 characters.
- `add-facility`: one per health facility. The PIN is what facility staff type into the facility app.
- `add-device`: one per health worker's phone. It prints a **device token**: a long code of 64 letters and numbers. Copy it carefully; it is shown only once. If it is lost, run the command again with a new `--vht` and revoke the old one with `node src/cli.js revoke-device --vht VHT-0412`.

---

## Part 3: Connect a phone

1. On the phone, open MamaSignal → **Settings**.
2. **Server address**: type the address from Step 5, starting with `https://`.
3. **Phone token**: paste the device token from Part 2.
4. Tap **Save**, then **Sync now**. "Last synced" shows the time when it worked.

Sample mothers are never sent to the server, so the server only sees mothers you register for real.

---

## Part 4: Switch on real SMS (later)

1. Open an account at **Africa's Talking**, test in their sandbox first, and register a sender ID if you want messages to come from "MamaSignal".
2. In Render → your service → **Environment**, change or add:
   - `SMS_PROVIDER` = `africastalking`
   - `AT_USERNAME` = your Africa's Talking username (`sandbox` while testing)
   - `AT_API_KEY` = your API key
   - `AT_SANDBOX` = `1` while testing, remove it for real messages
   - `AT_SENDER_ID` = your sender ID, if you have one
3. Click **Save Changes**. Render restarts the server with the new settings.
4. Check sent messages in the Shell: `node src/cli.js outbox`.

---

## Everyday care

**Updates.** Each time you commit changes on GitHub, Render rebuilds and restarts the server by itself. Because it has a disk, it is offline for a few seconds during the restart. Phones simply sync again later.

**Backups.** Two kinds run without you doing anything:
- The server writes a full copy of the database every day to `/var/data/backups`, keeping the last 14 days.
- Render takes a snapshot of the whole disk every 24 hours and keeps it for 7 days (Render → your service → **Disk**).

Both live with Render, so **once a month keep a copy yourself**:
1. In the Shell type `ls /var/data/backups` and note the newest file name.
2. Type `wormhole send /var/data/backups/mamasignal-2027-01-31.db` (use the real name). It prints a code such as `7-crossover-clockwork`.
3. On your Mac, in Terminal, install the receiver once with `pip3 install magic-wormhole`, then type `wormhole receive` and enter the code. The file lands in your current folder. Keep it on an encrypted drive: it contains patient data.

**Research export.** From the district dashboard, or in the Shell: `node src/cli.js research-export > /var/data/research.csv`.

**Pausing.** To stop paying while you are not testing, open the service → **Settings** → **Suspend**. The disk and data are kept (the disk is still charged, about $0.25 a month). **Resume** starts it again.

**Your own address (optional).** If you buy a domain such as `mamasignal.ug`, add it under **Settings → Custom Domains** and follow Render's instructions. Then use the new address on the phones.

## If something goes wrong

| What you see | What to do |
| --- | --- |
| Deploy fails, log mentions `node:sqlite` | Check `NODE_VERSION` is `22` |
| Status "Live", but the page does not open | Wait a minute and reload; check the address starts with `https://` |
| Phone says the server did not accept the token | Copy the token again with no spaces, or create a new one with `add-device` |
| Data disappeared after a restart | `DB_PATH` is not on the disk: it must start with `/var/data/` |
| Facility app says wrong PIN | Run `add-facility` again with the same `--id` and a new `--pin` |
