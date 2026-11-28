# Stone Plague (Taş Salgını) — NeoForge 1.21.1

Taş canlılar doğal olarak doğar, dokundukları canlıyı taşa çevirir. Sadece **kimse bakmazken** hareket ederler ve sadece **kazma** ile kırılabilirler. Oyuncuya dokunurlarsa oyuncu ölür ve yerinde ona uzanan bir taş heykel kalır.

![Taş canlılar](screenshot.png)

## Kurulum
1. **[stoneplague-0.1.0.jar](download/stoneplague-0.1.0.jar)** dosyasını indir (sayfada sağ üstteki indirme düğmesi).
2. Minecraft 1.21.1 için NeoForge 21.1.x kur.
3. Jar'ı `.minecraft/mods` klasörüne at.

## Mekanikler
- Herhangi bir canlı taşlaşabilir (vanilla + diğer modlar).
- Her küp yüzeyi (kafanın önü, kolun yanı...) taş deseninin kendi boyutunda ayrı bir parçasıyla kaplanır; her canlı farklı parçalar alır. `config/stoneplague-client.toml` → `partShading = true` her parçaya hafif farklı ton ve yukarıdan aşağı koyulaşma verir.
- Deseni değiştirmek için: `tools/stone_tile.png` (32x32, kenarları birleşen) → 4x4 döşeyip `assets/stoneplague/textures/entity/stone.png` (128x128) olarak kaydet.
- Bir oyuncu görüyorsa (60° koni + görüş hattı, cam görüşü engellemez) tamamen donar: hareket, kafa, animasyon.
- Körlük/Karanlık efekti olan oyuncu donduramaz.
- Ok/mermi seker; ateş, lav, patlama, düşme vb. işlemez. Sadece kazma (ve /kill).
- Ölünce cobblestone (bazen gravel) düşürür.
- Her taş canlı saldırgandır: yürüyenler yol bularak, uçanlar (arı, papağan, yarasa, ghast, phantom...) havada süzülerek, su canlıları suda yüzerek gelir. Bakınca uçanlar havada asılı kalır.
- Vanilla saldırıları (slime teması, balon balığı vb.) devre dışı; tek saldırıları dokunup taşlaştırmak.
- Ejderha, Wither, Warden, Elder Guardian bağışık (`data/stoneplague/tags/entity_type/petrification_immune.json`).

## Karanlık, ışık ve göz kırpma
- **Karanlıkta göremezsin:** Taş canlının bulunduğu yerin ışığı `minLightToSee` (varsayılan 5) altındaysa bakılsa bile hareket eder. Ay ışıklı açık gece = 4, yani gece dışarısı da tehlikeli.
- **Işık = güvenlik:** Meşale/fener ışığında görebilirsin. Elinde meşale, fener veya ışık saçan bir blok tutarsan 7 blok çevren aydınlık sayılır. Gece görüşü iksiri de işe yarar.
- **Işıkları söndürürler:** Kimse bakmazken yakındaki ışıklara gidip söndürürler: meşale → yanmış çubuk, fener devrilir, mum/kamp ateşi söner, balkabağı fener → oyma balkabağı. `mobGriefing` kuralına uyar.
- **Göz kırpma:** Yakında taş canlı varken gözlerin kurur (sol alttaki göz ve çubuk). Çubuk dolunca otomatik göz kırparsın: 0.3 sn hiçbir şey göremezsin ve taş canlılar hareket eder. **B** tuşuyla istediğin an kırpıp sayacı sıfırla (tuş Kontroller menüsünden değiştirilebilir).

## Atmosfer
- **Taş sürtünme sesi:** Bakılmadığında hareket eden taş canlıdan gelir (konumlu, ~16 blok).
- **Kalp atışı:** Taş canlı yaklaştıkça hızlanır ve yükselir (sadece sen duyarsın).
- **Çatlama sesi:** Bir canlı taşa dönüşürken.
- **Ekran kenarı kararması** yaklaştıkça artar, kalp atışıyla nabız gibi atar; çok yakındayken **hafif kamera titremesi**.
- Hepsi `config/stoneplague-client.toml` dosyasından kapatılabilir (`heartbeat`, `screenDarkening`, `cameraShake`, `presenceRange`). Ses seviyesi: Ayarlar → Müzik ve Sesler → Düşman Yaratıklar.
- Sesler `tools/gen_sounds.py` ile sıfırdan üretildi (telifsiz).

## Komutlar (op)
- `/stoneplague petrify <hedefler>` — örn. `/stoneplague petrify @e[type=cow,distance=..10]`
- `/stoneplague cure <hedefler>`

## Ayarlar
`config/stoneplague-common.toml`: doğal spawn şansı, yakın sınır, av menzili, hız (`moveSpeed`, blok/saniye, varsayılan 7 — oyuncu koşusu ~5.6), görüş açısı/mesafesi, oyuncu taşlaşması, kazma hasar çarpanı.

## Geliştirme
- `./gradlew build` — jar
- `./gradlew runClient` — oyunu test et
- `./gradlew runGameTestServer` — otomatik testler (bulaşma, brain mob'lar, dokunulmazlık, kalıcılık, bakınca donma, oyuncunun heykele dönüşmesi)
