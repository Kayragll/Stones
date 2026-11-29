"""Stone Plague ses efektlerini sıfırdan sentezler (telifsiz).

Kullanım: python3 tools/gen_sounds.py
Çıktı: src/main/resources/assets/stoneplague/sounds/*.ogg  (mono, 44.1 kHz, ffmpeg + libvorbis gerekir)
"""
import os
import subprocess
import tempfile
import wave

import numpy as np

SR = 44100
OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "stoneplague", "sounds")


def lowpass(x, cutoff):
    a = np.exp(-2 * np.pi * cutoff / SR)
    y = np.empty_like(x)
    acc = 0.0
    for i, v in enumerate(x):
        acc = (1 - a) * v + a * acc
        y[i] = acc
    return y


def highpass(x, cutoff):
    return x - lowpass(x, cutoff)


def bandpass(x, lo, hi):
    return lowpass(highpass(x, lo), hi)


def env_exp(n, tau_s):
    return np.exp(-np.arange(n) / (tau_s * SR))


def fade(x, fin=0.01, fout=0.05):
    n_in, n_out = int(fin * SR), int(fout * SR)
    x[:n_in] *= np.linspace(0, 1, n_in)
    x[-n_out:] *= np.linspace(1, 0, n_out)
    return x


def normalize(x, peak_db=-3.0):
    peak = np.max(np.abs(x)) + 1e-9
    return x / peak * (10 ** (peak_db / 20))


def write_ogg(name, x):
    os.makedirs(OUT, exist_ok=True)
    pcm = (np.clip(x, -1, 1) * 32767).astype(np.int16)
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
        path = tmp.name
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(pcm.tobytes())
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", path, "-ac", "1", "-c:a", "libvorbis", "-q:a", "5",
                    os.path.join(OUT, name + ".ogg")], check=True)
    os.remove(path)


# ------------------------------------------------------------------ taş sürtünme
def grind(seed, dur=0.7):
    """Ağır taşın zeminde sürtünmesi: takılıp kayan (stick-slip) gürültü taneleri + alçak gümbürtü."""
    rng = np.random.default_rng(seed)
    n = int(dur * SR)
    out = np.zeros(n)
    t = 0
    while t < n:
        g = int(rng.uniform(0.015, 0.06) * SR)          # tane uzunluğu
        if t + g > n:
            break
        noise = rng.standard_normal(g)
        grain_env = np.hanning(g) * rng.uniform(0.4, 1.0)
        out[t:t + g] += noise * grain_env
        t += int(g * rng.uniform(0.35, 0.9))              # taneler üst üste biner
    scrape = bandpass(out, rng.uniform(160, 240), rng.uniform(900, 1400))
    grit = highpass(out, 2500) * 0.12                     # ince kum/çakıl
    brown = lowpass(np.cumsum(rng.standard_normal(n)) * 0.02, 90)
    brown -= lowpass(brown, 20)
    rumble = brown / (np.max(np.abs(brown)) + 1e-9) * 0.5
    x = scrape + grit + rumble * np.max(np.abs(scrape))
    return normalize(fade(x, 0.04, 0.12), -4.0)


# ------------------------------------------------------------------ gümbürtü (çatlamada kullanılır)
def thump(freq0, freq1, dur, tau, amp):
    n = int(dur * SR)
    tt = np.arange(n) / SR
    f = freq1 + (freq0 - freq1) * np.exp(-tt / 0.03)    # hızlı perde düşüşü
    phase = 2 * np.pi * np.cumsum(f) / SR
    body = np.sin(phase) * env_exp(n, tau)
    # hafif doygunluk: üst harmonikler eklenir, küçük hoparlörlerde de duyulur
    body = np.tanh(body * 2.2) / np.tanh(2.2)
    return body * amp


# ------------------------------------------------------------------ taşa dönüşme (çatlama)
def crack_burst(rng, strength):
    n = int(rng.uniform(0.004, 0.012) * SR)
    noise = highpass(rng.standard_normal(n), 1800) * env_exp(n, rng.uniform(0.0015, 0.004))
    m = int(0.05 * SR)
    ping_f = rng.uniform(1400, 3800)
    ping = np.sin(2 * np.pi * ping_f * np.arange(m) / SR) * env_exp(m, rng.uniform(0.006, 0.018)) * 0.35
    out = np.zeros(m)
    out[:n] += noise
    out += ping
    return out * strength


def petrify(seed, dur=1.4):
    """Yayılan çatlaklar (sıklaşan çıtırtılar) + sonda büyük kırılma ve gümbürtü + dökülen çakıl."""
    rng = np.random.default_rng(seed)
    n = int(dur * SR)
    x = np.zeros(n)
    # çıtırtılar: başta seyrek, sonra sıklaşır
    t = 0.0
    while t < 0.85:
        gap = 0.11 * (1 - t / 0.95) + 0.012
        t += rng.uniform(0.5, 1.5) * gap
        i = int(t * SR)
        c = crack_burst(rng, rng.uniform(0.35, 0.8) * (0.6 + t * 0.6))
        if i + len(c) < n:
            x[i:i + len(c)] += c
    # ana kırılma
    main = int(0.86 * SR)
    for _ in range(6):
        c = crack_burst(rng, rng.uniform(0.9, 1.3))
        j = main + int(rng.uniform(0, 0.03) * SR)
        x[j:j + len(c)] += c
    thud = thump(120, 55, 0.5, 0.12, 1.1)
    x[main:main + len(thud)] += thud
    # taş gövdenin gıcırtısı (çatlarken)
    groan_n = int(0.8 * SR)
    groan = bandpass(rng.standard_normal(groan_n), 120, 500) * np.hanning(groan_n) * 0.25
    x[int(0.1 * SR):int(0.1 * SR) + groan_n] += groan
    # dökülen çakıl
    for _ in range(14):
        k = main + int(rng.uniform(0.05, 0.5) * SR)
        c = crack_burst(rng, rng.uniform(0.1, 0.3))
        if k + len(c) < n:
            x[k:k + len(c)] += c
    return normalize(fade(x, 0.002, 0.15), -1.5)


# ------------------------------------------------------------------ alev titremesi
def torch_flicker(seed=7, dur=1.5):
    """Alev çırpınır: sıkışık çatırtılar + nefes gibi hışırtı dalgaları, sonunda boğuk fışş."""
    rng = np.random.default_rng(seed)
    n = int(dur * SR)
    tt = np.arange(n) / SR
    # hışırtı: bant geçiren gürültü, düzensiz genlik (alev çırpınması 6-11 Hz)
    hiss = bandpass(rng.standard_normal(n), 900, 5000)
    flutter = 0.55 + 0.45 * np.sin(2 * np.pi * (7 + 3 * np.sin(2 * np.pi * 0.7 * tt)) * tt)
    hiss *= flutter * np.clip(1.2 - tt / dur, 0.2, 1.0) * 0.35
    # çatırtılar
    crackle = np.zeros(n)
    for _ in range(70):
        i = rng.integers(0, int(n * 0.85))
        m = int(rng.uniform(0.001, 0.004) * SR)
        crackle[i:i + m] += highpass(rng.standard_normal(m), 2000) * env_exp(m, 0.0008) * rng.uniform(0.3, 1.0)
    # sonda sönme: alçalan boğuk fışş
    fz = int(0.45 * SR)
    fizz = lowpass(rng.standard_normal(fz), 2500) * np.linspace(1, 0, fz) ** 1.5 * 0.6
    x = hiss + crackle * 0.8
    x[-fz:] += fizz
    return normalize(fade(x, 0.02, 0.1), -3.0)


# ------------------------------------------------------------------ Taş Kalbi borozanı
def heart_horn(seed=11, dur=4.2):
    """Toprağın altından gelen boğuk borozan: alçak pirinç tonu, kısık parlaklık, vibrato, sonda aşağı sönme, mağara yankısı."""
    rng = np.random.default_rng(seed)
    n = int(dur * SR)
    tt = np.arange(n) / SR
    attack, release = 0.45, 1.3
    body_end = dur - release - 0.6
    amp = np.clip(tt / attack, 0, 1) ** 1.5
    amp *= np.where(tt > body_end, np.exp(-(tt - body_end) / (release * 0.45)), 1.0)
    # perde: başta hafif aşağıdan kayma, ortada vibrato, sonda aşağı iniş
    f0 = 52.0
    scoop = 1 - 0.035 * np.exp(-tt / 0.12)
    vib = 1 + 0.004 * np.sin(2 * np.pi * 4.6 * tt) * np.clip((tt - 0.6) / 0.8, 0, 1)
    sag = 1 - 0.07 * np.clip((tt - body_end) / release, 0, 1) ** 1.6
    freq = f0 * scoop * vib * sag
    # parlaklık: nefes girerken açılır, sonra kısık/boğuk kalır
    cutoff = 140 + 520 * np.clip(tt / 0.35, 0, 1) * np.exp(-np.clip(tt - 0.35, 0, None) / 1.2) + 160
    x = np.zeros(n)
    for voice, detune, gain in [(0, 1.0, 1.0), (1, 1.006, 0.7), (2, 0.5, 0.35)]:   # iki borozan + alt oktav
        phase = 2 * np.pi * np.cumsum(freq * detune) / SR + rng.random() * 6
        for k in range(1, 28):
            fk = freq * detune * k
            w = (1.0 / k) / (1 + (fk / cutoff) ** 4)      # testere dişi + kısık alçak geçiren
            x += gain * w * np.sin(k * phase)
    x *= amp
    x = np.tanh(x * 1.4)                                    # hafif "blat" doygunluğu
    breath = bandpass(rng.standard_normal(n), 200, 900) * amp * 0.03
    x = x + breath
    # mağara yankısı
    out = x.copy()
    for delay, g in [(0.29, 0.38), (0.61, 0.22), (1.05, 0.12)]:
        d = int(delay * SR)
        out[d:] += lowpass(x[:-d], 600) * g
    return normalize(fade(out, 0.01, 0.4), -1.5)


if __name__ == "__main__":
    write_ogg("heart_horn", heart_horn())
    write_ogg("torch_flicker", torch_flicker())
    for i in range(1, 4):
        write_ogg(f"stone_grind{i}", grind(seed=10 + i))
        write_ogg(f"petrify{i}", petrify(seed=20 + i))
    print("sesler üretildi:", sorted(os.listdir(OUT)))
