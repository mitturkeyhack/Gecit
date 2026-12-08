#!/usr/bin/env bash
# Gecit sunucu kurulumu — Ubuntu instance uzerinde root olarak calisir.
# Trojan-over-TLS (Xray) + Let's Encrypt (sslip.io) kurar.
set -euo pipefail

IP=$(curl -s https://api.ipify.org)
DOMAIN="${IP//./-}.sslip.io"
PW=$(head -c 16 /dev/urandom | od -An -tx1 | tr -d ' \n')

export DEBIAN_FRONTEND=noninteractive
apt-get update -y
apt-get install -y curl socat cron iptables-persistent >/dev/null 2>&1 || apt-get install -y curl socat cron

# OS guvenlik duvarinda 80/443 ac (Oracle Ubuntu imajlari varsayilan engeller)
iptables -I INPUT -p tcp --dport 80 -j ACCEPT || true
iptables -I INPUT -p tcp --dport 443 -j ACCEPT || true
netfilter-persistent save 2>/dev/null || (mkdir -p /etc/iptables && iptables-save > /etc/iptables/rules.v4) || true

# Let's Encrypt sertifikasi (HTTP-01, port 80 standalone)
curl -s https://get.acme.sh | sh -s email=admin@"$DOMAIN" >/dev/null 2>&1
~/.acme.sh/acme.sh --set-default-ca --server letsencrypt >/dev/null 2>&1
~/.acme.sh/acme.sh --issue --standalone -d "$DOMAIN" --httpport 80

mkdir -p /usr/local/etc/xray/cert
~/.acme.sh/acme.sh --install-cert -d "$DOMAIN" \
  --fullchain-file /usr/local/etc/xray/cert/fullchain.pem \
  --key-file /usr/local/etc/xray/cert/key.pem

# Xray kur
bash -c "$(curl -L https://github.com/XTLS/Xray-install/raw/main/install-release.sh)" @ install >/dev/null 2>&1

# Trojan + TLS config (port 443)
cat >/usr/local/etc/xray/config.json <<EOF
{
  "log": { "loglevel": "warning" },
  "inbounds": [
    {
      "port": 443,
      "protocol": "trojan",
      "settings": { "clients": [ { "password": "$PW" } ] },
      "streamSettings": {
        "network": "tcp",
        "security": "tls",
        "tlsSettings": {
          "alpn": ["http/1.1"],
          "certificates": [
            {
              "certificateFile": "/usr/local/etc/xray/cert/fullchain.pem",
              "keyFile": "/usr/local/etc/xray/cert/key.pem"
            }
          ]
        }
      }
    }
  ],
  "outbounds": [ { "protocol": "freedom" } ]
}
EOF

# Xray'i root olarak calistir ve sertifika izinlerini ac (nobody okuyamiyordu)
mkdir -p /etc/systemd/system/xray.service.d
printf '[Service]\nUser=root\nGroup=root\n' > /etc/systemd/system/xray.service.d/override.conf
chmod 755 /usr/local/etc/xray /usr/local/etc/xray/cert
chmod 644 /usr/local/etc/xray/cert/fullchain.pem /usr/local/etc/xray/cert/key.pem

systemctl daemon-reload
systemctl enable xray >/dev/null 2>&1
systemctl restart xray
sleep 2

echo ""
echo "=================== GECIT SUNUCU HAZIR ==================="
echo "SERVER=$DOMAIN"
echo "PORT=443"
echo "SNI=$DOMAIN"
echo "PASSWORD=$PW"
echo "PROTOCOL=trojan-tls"
echo "XRAY_STATUS=$(systemctl is-active xray)"
echo "========================================================="
