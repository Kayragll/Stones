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

## Karanlık ve ışık
- **Karanlıkta göremezsin:** Taş canlının bulunduğu yerin ışığı `minLightToSee` (varsayılan 5) altındaysa bakılsa bile hareket eder. Ay ışıklı açık gece = 4, yani gece dışarısı da tehlikeli.
- **Işık = güvenlik:** Meşale/fener ışığında görebilirsin. Elinde meşale, fener veya ışık saçan bir blok tutarsan 7 blok çevren aydınlık sayılır. Gece görüşü iksiri de işe yarar.
- **Işıkları söndürürler:** Kimse bakmazken yakındaki ışıklara gidip söndürürler: meşale → yanmış çubuk, fener devrilir, mum/kamp ateşi söner, balkabağı fener → oyma balkabağı. `mobGriefing` kuralına uyar.

## Taş yaratıklar

![Karartan, Taşlaşmış Golem ve Taş Kalbi](creatures_heart.png)

| Yaratık | Ne yapar |
|---|---|
| **Taş Heykel** | Taşa dönen oyuncunun heykeli; kolları uzanmış, avlanır. |
| **Karartan** | Uzun, koyu taş figür. Yakınındaki meşale/fener/mumlar titrer; kimse bakmazken yürümeden 12 blok uzaktaki ışıkları söndürür (söndüreceği ışık önce 1.5 sn şiddetle titrer — bakarsan vazgeçer). |
| **Taşlaşmış Golem** | Taşa dönmüş demir golem. Yavaş, 100 can. Yol bulamazsa dümdüz yürür ve önündeki blokları kırar (obsidyen/ana kaya hariç, `mobGriefing`'e uyar). |

Hepsi bakılınca donar, sadece kazmayla kırılır. Taşlaşmış Topraklar'da ve Taş Kalbi odasında doğarlar; doğurma yumurtaları yaratıcı menüde.

## Taş Kalbi (yeraltı monoliti)
- Yeraltında (y -40 ile 0 arası) nadiren bir mağara odası oluşur; ortasında taş bir monolit ve monolitin açık katında nabız gibi atan **Taş Kalbi**.
- **Ses:** Derin bir nabız atar; ~64 bloktan duyulur ve yaklaştıkça yükselir — sesi takip ederek bulursun. 28 blok içinde kalp atışı ve ekran kararması da başlar.
- **Yüzeydeki iz:** Kalbin üstündeki yüzey zamanla genişleyen bir alanda Taşlaşmış Topraklar'a döner (6'dan 40 blok yarıçapa).
- **Salgının kaynağı:** Biyom yalnızca bir Taş Kalbi'nin 96 blok yakınında kendiliğinden yayılır (`spreadRequiresHeart`).
- **Muhafızlar:** Odada her zaman birkaç taş yaratık bulunur.
- **Kırmak:** Çok sert (en az demir kazma). Kırılınca 48 blok içindeki bütün taş canlılar paramparça olur, yayılma durur, 250 XP düşer.
- Komut: `/stoneplague heart` — bulunduğun yerin 12 blok altına bir monolit odası oluşturur (dolu kaya gerekir).

## Taşlaşmış Topraklar (yayılan biyom)

![Taşlaşmış Topraklar](biome.png)

- **Nasıl doğar:** Her taş canlı ~30 saniyede bir altındaki küçük bir alanı taşlaştırır; taş canlıların toplandığı yerde biyom kendiliğinden ortaya çıkar. Oyuncu taşa dönüştüğü yerde de bir leke oluşur.
- **Yayılır:** Oyuncuların çevresinde biyom kenarlarından yavaşça büyür.
- **Görünüm:** Gürültü haritasıyla lekeler halinde karışık zemin: taş, kırıktaş, yosunlu kırıktaş, yosun, çatlak/yosunlu taş tuğla, çakıl, andezit, tüf, düz taş, kırık derin kayrak. Yer yer moloz basamakları, küçük kayalar ve yosun halısı. Grimsi gök, sis ve havada kül.
- **Taşlaşmış ağaçlar, doğa geri alıyor:** Gövde ve yapraklar taşa döner (yosunlu taş taç, arada boşluklar). Taçların altından parlayan meyveli mağara sarmaşıkları sarkar, gövdeleri sarmaşık ve parlayan liken sarar, üstleri yosunla kaplanır. Parlayan meyveler gece küçük ışık cepleri oluşturur — taş canlılar o ışıkta görülür.
- **Taş heykeller doğar:** Biyomda doğan her canlı taşlaşmış doğar (48 blokta en fazla `biomeStatueCap`, varsayılan 10). Taş Heykel varlığı da burada doğal olarak doğar.
- **Oyuncu yapıları güvende:** Sadece doğal zemin, bitkiler ve doğal ağaçlar (üstünde doğal yaprak olan gövdeler) değişir. Tarlalar, tahta, tuğla, kütük evler, oyuncunun koyduğu yapraklar korunur. Su ve lav değişmez.
- Ayarlar: `petrifyTerrain`, `mobCorruptInterval`, `spreadAttempts`, `biomeStatueCap`. `mobGriefing` kapalıysa zemin değişmez.
- Komut: `/stoneplague biome <yarıçap>` bulunduğun yerde bir leke oluşturur.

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
- `/stoneplague biome <yarıçap>` — bulunduğun yeri taşlaştır
- `/stoneplague heart` — altında bir Taş Kalbi monoliti oluştur

## Ayarlar
`config/stoneplague-common.toml`: doğal spawn şansı, yakın sınır, av menzili, hız (`moveSpeed`, blok/saniye, varsayılan 7 — oyuncu koşusu ~5.6), görüş açısı/mesafesi, oyuncu taşlaşması, kazma hasar çarpanı.

## Geliştirme
- `./gradlew build` — jar
- `./gradlew runClient` — oyunu test et
- `./gradlew runGameTestServer` — otomatik testler (bulaşma, brain mob'lar, dokunulmazlık, kalıcılık, bakınca donma, oyuncunun heykele dönüşmesi)
