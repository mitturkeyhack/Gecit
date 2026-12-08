#!/usr/bin/env bash
# Gecit — Oracle Cloud Shell'de calisir.
# Always Free ag + VM.Standard.E2.1.Micro (Ubuntu 22.04) olusturur, sonra sunucuyu kurar.
set -euo pipefail

RAW="https://raw.githubusercontent.com/mitturkeyhack/Gecit/main/server/install.sh"

echo ">> Tenancy ve availability domain aliniyor..."
T=$(oci iam availability-domain list --query 'data[0]."compartment-id"' --raw-output)
AD=$(oci iam availability-domain list --query 'data[0].name' --raw-output)
echo "   compartment=$T"
echo "   AD=$AD"

echo ">> Mevcut gecit-vcn var mi diye bakiliyor..."
VCN=$(oci network vcn list -c "$T" --display-name gecit-vcn --query 'data[0].id' --raw-output 2>/dev/null || true)
if [ -z "${VCN:-}" ] || [ "$VCN" = "null" ]; then
  echo ">> VCN olusturuluyor..."
  VCN=$(oci network vcn create -c "$T" --cidr-blocks '["10.0.0.0/16"]' --display-name gecit-vcn --query 'data.id' --raw-output)
  IGW=$(oci network internet-gateway create -c "$T" --vcn-id "$VCN" --is-enabled true --display-name gecit-igw --query 'data.id' --raw-output)
  RT=$(oci network route-table create -c "$T" --vcn-id "$VCN" --display-name gecit-rt \
       --route-rules '[{"destination":"0.0.0.0/0","networkEntityId":"'"$IGW"'"}]' --query 'data.id' --raw-output)
  SL=$(oci network security-list create -c "$T" --vcn-id "$VCN" --display-name gecit-sl \
       --egress-security-rules '[{"destination":"0.0.0.0/0","protocol":"all","isStateless":false}]' \
       --ingress-security-rules '[
         {"source":"0.0.0.0/0","protocol":"6","isStateless":false,"tcpOptions":{"destinationPortRange":{"min":22,"max":22}}},
         {"source":"0.0.0.0/0","protocol":"6","isStateless":false,"tcpOptions":{"destinationPortRange":{"min":80,"max":80}}},
         {"source":"0.0.0.0/0","protocol":"6","isStateless":false,"tcpOptions":{"destinationPortRange":{"min":443,"max":443}}}
       ]' --query 'data.id' --raw-output)
  SUB=$(oci network subnet create -c "$T" --vcn-id "$VCN" --cidr-block 10.0.1.0/24 --display-name gecit-sub \
        --route-table-id "$RT" --security-list-ids '["'"$SL"'"]' --query 'data.id' --raw-output)
else
  echo ">> VCN zaten var, subnet aliniyor..."
  SUB=$(oci network subnet list -c "$T" --vcn-id "$VCN" --query 'data[0].id' --raw-output)
fi
echo "   subnet=$SUB"

echo ">> SSH anahtari hazirlaniyor..."
mkdir -p ~/.ssh
[ -f ~/.ssh/gecit ] || ssh-keygen -t rsa -b 2048 -N "" -f ~/.ssh/gecit >/dev/null

echo ">> Ubuntu 22.04 imaji bulunuyor..."
IMG=$(oci compute image list -c "$T" --operating-system "Canonical Ubuntu" --operating-system-version "22.04" \
      --shape "VM.Standard.E2.1.Micro" --sort-by TIMECREATED --query 'data[0].id' --raw-output)
echo "   image=$IMG"

echo ">> Mevcut gecit-sunucu var mi?"
INST=$(oci compute instance list -c "$T" --display-name gecit-sunucu --lifecycle-state RUNNING --query 'data[0].id' --raw-output 2>/dev/null || true)
if [ -z "${INST:-}" ] || [ "$INST" = "null" ]; then
  echo ">> Instance baslatiliyor (RUNNING olmasi beklenecek, birkac dakika)..."
  INST=$(oci compute instance launch -c "$T" --availability-domain "$AD" \
         --shape VM.Standard.E2.1.Micro --image-id "$IMG" --subnet-id "$SUB" \
         --assign-public-ip true --display-name gecit-sunucu \
         --ssh-authorized-keys-file ~/.ssh/gecit.pub \
         --wait-for-state RUNNING --query 'data.id' --raw-output)
fi
echo "   instance=$INST"

echo ">> Genel IP aliniyor..."
IP=$(oci compute instance list-vnics --instance-id "$INST" --query 'data[0]."public-ip"' --raw-output)
echo "   PUBLIC_IP=$IP"

echo ">> Sunucu aciliyor, SSH bekleniyor..."
for i in $(seq 1 30); do
  if ssh -o StrictHostKeyChecking=no -o ConnectTimeout=5 -i ~/.ssh/gecit ubuntu@"$IP" true 2>/dev/null; then break; fi
  sleep 10
done

echo ">> Sunucu yazilimi kuruluyor (Xray + TLS)..."
ssh -o StrictHostKeyChecking=no -i ~/.ssh/gecit ubuntu@"$IP" "curl -sL $RAW | sudo bash"

echo ""
echo ">> BITTI. Yukaridaki 'GECIT SUNUCU HAZIR' kutusundaki bilgileri uygulamaya gireceğiz."
