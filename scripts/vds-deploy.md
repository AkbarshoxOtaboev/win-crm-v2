# WinCRM — VDS (prod) ishga tushirish

Frontend Vite build JAR ichiga qadoqlanadi (`-Pprod`). Bitta JAR + `.env` yetadi.

## 1. Serverda kerakli dasturlar

```bash
# Ubuntu / Debian misol
sudo apt update
sudo apt install -y openjdk-21-jre-headless postgresql redis-server nginx
java -version   # 21+
redis-cli ping  # PONG
```

## 2. PostgreSQL baza (pgAdmin)

### Variant A — faqat sichqoncha (pgAdmin UI)

1. pgAdmin oching → serverga `postgres` superuser bilan ulaning.
2. **Login/Group Roles** → Create → Login/Group Role  
   - General → Name: `wincrm`  
   - Definition → Password: kuchli parol  
   - Privileges → Can login? **Yes**
3. **Databases** → Create → Database  
   - Database: `wincrm_db`  
   - Owner: `wincrm`  
   - Encoding: `UTF8`
4. `wincrm_db` ochilganini tekshiring (Tables hali bo‘sh bo‘lishi mumkin — Spring `ddl-auto: update` jadvallarni o‘zi yaratadi).

### Variant B — SQL skript

1. Repo dagi `scripts/setup-postgres.sql` ni oching.
2. `CHANGE_ME_DB_PASSWORD` ni o‘zingizning parolingizga almashtiring.
3. pgAdmin → **postgres** baza → Query Tool → **QADAM A** qismini Execute.
4. Databases → **wincrm_db** → Query Tool → **QADAM B** qismini Execute.

### .env da moslash

```env
DB_URL=jdbc:postgresql://127.0.0.1:5432/wincrm_db
DB_USERNAME=wincrm
DB_PASSWORD=<pgAdmin da bergan parol>
```

> PostgreSQL VDS da bo‘lsa `127.0.0.1` qoldiring. Boshqa hostda bo‘lsa IP/hostname yozing va `pg_hba.conf` da ruxsat bering.

## 3. Redis

```bash
sudo systemctl enable --now redis-server
# .env:
# REDIS_HOST=127.0.0.1
# REDIS_PORT=6379
```

## 4. Prod fayllarni tayyorlash (lokal yoki CI)

```bash
# Loyiha ildizida
./scripts/build-jar.sh
# Natija: target/win-crm-0.0.1-SNAPSHOT.jar (yoki shunga o‘xshash)
```

Windows PowerShell:

```powershell
.\scripts\build-jar.ps1
```

## 5. VDS ga joylash

```bash
sudo useradd -r -m -d /opt/wincrm -s /bin/bash wincrm || true
sudo mkdir -p /opt/wincrm /var/wincrm/uploads
sudo chown -R wincrm:wincrm /opt/wincrm /var/wincrm

# JAR va .env
scp target/win-crm-*.jar user@VDS_IP:/tmp/win-crm.jar
scp .env.example user@VDS_IP:/tmp/wincrm.env

ssh user@VDS_IP
sudo mv /tmp/win-crm.jar /opt/wincrm/win-crm.jar
sudo mv /tmp/wincrm.env /opt/wincrm/.env
sudo nano /opt/wincrm/.env   # parollar, domen, JWT
sudo chown wincrm:wincrm /opt/wincrm/win-crm.jar /opt/wincrm/.env
sudo chmod 600 /opt/wincrm/.env
```

`.env` majburiy maydonlar:

| Kalit | Izoh |
|--------|------|
| `SPRING_PROFILES_ACTIVE=prod` | Prod profil |
| `DB_*` | Yuqoridagi PostgreSQL |
| `REDIS_*` | Redis |
| `JWT_SECRET` | Kamida 32 belgi, tasodifiy |
| `FILE_UPLOAD_DIR` | Masalan `/var/wincrm/uploads` |
| `CORS_ALLOWED_ORIGINS` | `https://domen.uz` (vergul bilan bir nechta) |
| `ESKIZ_*` / `TELEGRAM_*` | Kerak bo‘lsa |

Namuna: repodagi `.env.example`.

## 6. systemd

```bash
sudo cp /path/to/repo/scripts/wincrm.service /etc/systemd/system/wincrm.service
sudo systemctl daemon-reload
sudo systemctl enable --now wincrm
sudo systemctl status wincrm
sudo journalctl -u wincrm -f
```

Tekshiruv:

```bash
curl -sI http://127.0.0.1:8081/ | head
# Login: admin / admin  (birinchi ishga tushganda yaratiladi)
```

## 7. Nginx (tavsiya)

```nginx
server {
    listen 80;
    server_name your-domain.uz;

    client_max_body_size 30M;

    location / {
        proxy_pass http://127.0.0.1:8081;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

HTTPS uchun `certbot` qo‘shing. `.env` da `CORS_ALLOWED_ORIGINS` ni shu domen bilan yangilang.

## 8. Yangilash (deploy qayta)

```bash
./scripts/build-jar.sh
scp target/win-crm-*.jar user@VDS:/tmp/win-crm.jar
ssh user@VDS 'sudo mv /tmp/win-crm.jar /opt/wincrm/win-crm.jar && sudo systemctl restart wincrm'
```

Jadvallar `ddl-auto: update` bilan avtomatik yangilanadi — prodda muhim migratsiyalarni oldin backup oling:

```bash
sudo -u postgres pg_dump wincrm_db > /root/wincrm_db-$(date +%F).sql
```

## Muammolar

| Belgi | Tekshirish |
|--------|------------|
| DB ulanmaydi | `.env` `DB_*`, PostgreSQL ishlayaptimi, baza/user bormi |
| Redis xato | `redis-cli ping`, `REDIS_HOST` |
| UI ochilmaydi / CORS | `CORS_ALLOWED_ORIGINS` domeni, Nginx proxy |
| 502 | `systemctl status wincrm`, `journalctl -u wincrm` |
