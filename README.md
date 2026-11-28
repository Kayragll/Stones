# Stone Plague (Taş Salgını) — NeoForge 1.21.1

Taş canlılar doğal olarak doğar, dokundukları canlıyı taşa çevirir. Sadece **kimse bakmazken** hareket ederler ve sadece **kazma** ile kırılabilirler. Oyuncuya dokunurlarsa oyuncu ölür ve yerinde ona uzanan bir taş heykel kalır.

![Taş stilleri: klasik, heykel, yosunlu](screenshot.png)

## Kurulum
`build/libs/stoneplague-0.1.0.jar` dosyasını NeoForge 21.1.x kurulu Minecraft 1.21.1'in `mods` klasörüne at.

## Mekanikler
- Herhangi bir canlı taşlaşabilir (vanilla + diğer modlar).
- Görünüm: 3 stil (`config/stoneplague-client.toml` → `stoneStyle`): `STATUE` (varsayılan, yıpranmış heykel taşı), `CLASSIC` (klasik taş), `MOSSY` (yosunlu). Oyun açıkken değiştirilebilir.
- Desen her modelin kendi texture boyutunda döşenir, gerilmez. Kendi texture'ını kullanmak için `assets/stoneplague/textures/entity/stone_<stil>.png` dosyasını değiştir (64x64, kenarları birleşen/tileable olmalı). Üretici script: `tools/gen_stone_textures.py`.
- Bir oyuncu görüyorsa (60° koni + görüş hattı, cam görüşü engellemez) tamamen donar: hareket, kafa, animasyon.
- Körlük/Karanlık efekti olan oyuncu donduramaz.
- Ok/mermi seker; ateş, lav, patlama, düşme vb. işlemez. Sadece kazma (ve /kill).
- Ölünce cobblestone (bazen gravel) düşürür.
- Uçan/yüzen canlılar taşlaşınca hareketsiz heykel olur (ama yine dokunanı taşlaştırır).
- Ejderha, Wither, Warden, Elder Guardian bağışık (`data/stoneplague/tags/entity_type/petrification_immune.json`).

## Komutlar (op)
- `/stoneplague petrify <hedefler>` — örn. `/stoneplague petrify @e[type=cow,distance=..10]`
- `/stoneplague cure <hedefler>`

## Ayarlar
`config/stoneplague-common.toml`: doğal spawn şansı, yakın sınır, av menzili, hız, görüş açısı/mesafesi, oyuncu taşlaşması, kazma hasar çarpanı.

## Geliştirme
- `./gradlew build` — jar
- `./gradlew runClient` — oyunu test et
- `./gradlew runGameTestServer` — otomatik testler (bulaşma, brain mob'lar, dokunulmazlık, kalıcılık, bakınca donma, oyuncunun heykele dönüşmesi)
