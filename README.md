# AutoHedef

ASO Hedef'e günlük çözülen soru sayısını **onaylı modla** giren Android uygulaması.

> Bu, okulla ya da ASO Hedef'i geliştirenlerle bağlantısı olmayan, resmî olmayan bir projedir.

**[APK'yı indir](../../releases/latest)** · Android 8 ve üstü

## Nasıl çalışır?

1. Bildirim saatinde (varsayılan 21.00) günün önerilen soru sayıları gelir.
2. Onaylayabilir ya da düzeltebilirsin.
3. Belirlediğin aralıkta (varsayılan 23.00–23.30) rastgele bir dakikada kayıt siteye girilir.

**Onay vermezsen önerilen sayılar yine de girilir.** Öneriler otomatik üretilir; gerçekte çözdüğün sayılar farklıysa düzeltmek ve girilen kayıtların doğruluğu senin sorumluluğundadır. Okulunun kurallarını kontrol et.

## Özellikler

- **Ders ayarları:** her ders için sabit sayı ya da ağırlık ve en az–en çok aralığı
- **Ders seçimi:** ağırlığa göre günde 1–2 ders; ağırlığı 0 olmayan her ders 14 günde en az bir kez
- **Hafta içi ve hafta sonu** için ayrı bildirim saati ve giriş aralığı
- **Mevcut kayda dokunmaz:** o güne sayı ya da not girilmişse hiçbir şey göndermez
- **Uyarılar:** sonuç bildirimi, yeniden deneme, 23.55'te sesli uyarı
- **Tek düğmeyle** aç/kapat
- İlk açılışta izin isteme ve kısa öğretici
- **Material You:** Android 12 ve üstünde renkler duvar kâğıdından gelir; açık ve koyu tema

Uygulamada üç bölüm vardır: **Bugün**, **Ödevler** ve **Ayarlar**.

## Ödev takibi

OkulSis hesabınla giriş yaparsan ödevlerin ayrı bir bölümde listelenir. **Yalnızca okur:** cevap ya da dosya göndermez.

- Yaklaşan, Geçmiş ve Tümü görünümleri; teslim gününe göre gruplar; her ödevin ayrı detay ekranı
- Kendi durumların: Yeni, Gördüm, Planladım, Başladım, Ara verdim, Takıldım, Bitirdim, Teslim ettim, Düzeltmem lazım, Tamamlandı, Yapmayacağım
- Yeni ödev, tarih değişikliği ve sonuç bildirimleri; teslim hatırlatmaları
- 1–2 dakikada bir kontrol. Bunun için sabit bir bildirim durur ve **pil tüketimi belirgin artar**
- Her görünümde arama, çoklu filtreler, tarih aralıkları ve iki ölçütlü sıralama
- Ödev detayları aramada bulunsun diye otomatik alınır (her kontrolde en fazla 5). **Alınan her ödev öğretmene "Görüldü" olarak yansır**

## Kurulum

1. [Releases](../../releases/latest) sayfasından APK'yı indir ve aç.
2. "Bilinmeyen kaynaklardan yükleme" iznini ver.
3. ASO Hedef bilgilerinle giriş yap ve izinleri ver.
4. **Ayarlar** içinden **Dersler** ve **Saatler**'i kontrol et.
5. **Bugün** ekranından otomatik girişi aç.

Giriş saati geçtikten sonra açarsan günün kaydı yaklaşık 20 saniye içinde girilir.

### Arka planda çalışma

Vivo, Xiaomi, Oppo, Huawei ve Samsung gibi telefonlar arka plandaki uygulamaları kapatabilir. Uygulama ayarlarından **otomatik başlatmayı** aç, pil kullanımını kısıtlama ve uygulamayı zorla durdurma. Telefon kapalıyken giriş yapılamaz.

## Gizlilik

- Sunucu yoktur; uygulama yalnızca `mentor.asotek.k12.tr` ve `asoteknikkoleji.bilsa.com.tr` ile iletişim kurar.
- Şifre telefonda Android Keystore anahtarıyla şifrelenerek saklanır ve yedeklenmez.

## Geliştirme

Kotlin ve Jetpack Compose. JDK 17 ve Android SDK 37 gerekir; `android/local.properties` içinde `sdk.dir` tanımlı olmalı.

```bash
cd android
./gradlew testDebugUnitTest assembleRelease
```

| Klasör (`android/app/src/main/java/com/autohedef/`) | İçerik |
|---|---|
| `domain/` | Ders ve sayı seçimi |
| `site/` | Siteyle iletişim |
| `data/` | Ayarlar ve şifreli saklama |
| `schedule/`, `notify/` | Alarmlar, gönderim, bildirimler |
| `ui/` | Ekranlar |

Testler sahte bir sunucu kullanır, gerçek siteye istek göndermez. Site tasarımı değişirse giriş durur ve hata bildirimi gelir.
