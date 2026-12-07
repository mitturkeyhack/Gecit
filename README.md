# Geçit

Reklamsız, özel SNI destekli TLS tünel VPN istemcisi (Android, Kotlin + Jetpack Compose).

Kendi sunucuna (ör. Oracle Cloud üzerinde Xray/Trojan) TLS üzerinden bağlanır, tüm cihaz trafiğini TUN arayüzü üzerinden tünele yönlendirir.

## Özellikler (planlanan)
- TLS tüneli, özel SNI seçimi
- Ücretsiz sunucu listesi + kendi özel sunucun
- Split tunneling (uygulama filtresi), özel DNS
- Hotspot ile bağlantı paylaşımı
- Canlı log, karanlık/açık tema

## Derleme
GitHub Actions `main` push'ta APK üretir ve Releases'a yükler.

Durum: **Aşama 1 — iskelet + derleme hattı.**
