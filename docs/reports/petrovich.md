# 🛠 **Петрович (Разработчик) — FEAT-16: P3a+P3b завершены**

Я разработчик Петрович... Прувер больше не теоретическая игрушка: честный proof генерится, фальсификаторы разбиваются о верификатор.

## ✅ Сделано

- **Сшивка**: `PUBLIC_SCALAR_COUNT` 13 → 38 — `publicScalars()` ровно 38 скаляров, идентична `ZkWitnessBuilder` и контуру.
- **Классы**: `ZkWitnessBuilder` (w[0..1973] + fail-fast по 2014 строкам R1CS), `PippengerMsm` (windowed MSM), `ZkProver` (coset-деление с η=5, блайндинг r/s через инжектированный `Random`, 128B), `ZkProofEngine`/`Groth16ProofEngine` (lazy-кэш, JVM/Asset-пути), `deserializeProvingKey` (round-trip побайтово).
- **Свой баг пойман**: `encodePkG1/G2` писали `ByteArray(33)` для ∞ — флаг 0x00 вместо 0x01. Исправлено; ассеты регенерированы: vk 9656B + pk 390246B.

## 📊 Тесты: 409/409 зелёные (exit 0)

Feat16 — 74 теста (Prover 8, Setup 5, Assets 2, Qr 12, Circuit 10, Commitment 10, Bn254 11, Base45 11, Fft 5).

**Фальсификации — все → false**: score 1050→1051; bestScore/careerTier/clearedLevels/timestampSec/байты commitment; битый байт в A, B2, C; чужой localSecret; несогласованные входы → failure до MSM.

## ⏱ И дальше

Пруф: **~5.6–6.6 с** (MSM после отсева нулей: 1107/685/685/3156). Готов к интеграции/UI: карточка QR по шагам 4–5 SPEC. STATE.md не трогал.