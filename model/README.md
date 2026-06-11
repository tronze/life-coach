# Recovery LSTM Model

This folder contains the first training pipeline for the LifeCoach recovery-risk
sequence model.

The Android app currently uses a deterministic baseline predictor. This model
pipeline trains the LSTM replacement against the same 14-day feature shape:

```text
[14 days, 7 features]
```

Features, in order:

1. `sleep_hours`
2. `stress_score`
3. `hrv`
4. `resting_heart_rate`
5. `heart_rate_average`
6. `schedule_density`
7. `incomplete_todos`

Labels in the current synthetic training run classify the recovery-risk level of
the final day in each 14-day window. This validates the LSTM feature pipeline and
classifier. Once real daily feedback exists, train the same architecture with
`target_level` set to next-day recovery risk.

Labels:

```text
0 = low recovery risk
1 = medium recovery risk
2 = high recovery risk
```

## Train With Synthetic Data

```bash
python3 model/train_recovery_lstm.py \
  --synthetic-samples 5000 \
  --epochs 35 \
  --hidden-size 24 \
  --output-dir model/artifacts
```

Outputs:

- `model/artifacts/recovery_lstm.npz`: trained NumPy LSTM weights
- `model/artifacts/metadata.json`: feature order, normalization stats, metrics
- `model/artifacts/training_log.csv`: epoch metrics

## Train With Real CSV Data

Use one row per day:

```csv
user_id,date,sleep_hours,stress_score,hrv,resting_heart_rate,heart_rate_average,schedule_density,incomplete_todos,target_level
u1,2026-05-01,7.1,38,51,63,74,2,1,0
```

`target_level` is optional. If missing, the script derives a weak label from the
same recovery-risk heuristic used for synthetic data. Real user feedback labels
are preferable.

```bash
python3 model/train_recovery_lstm.py --csv path/to/daily_features.csv
```

## Android Integration Note

The current artifact is a NumPy `.npz` model for local training validation.
For Android LiteRT/TFLite deployment, install TensorFlow in the model environment
and add a converter that maps the same weights and metadata to a `.tflite`
sequence classifier.

Current validated artifact:

```text
model/artifacts/recovery_lstm.npz
accuracy: 0.9973
macro_f1: 0.9958
validation_samples: 1100
```

These metrics are from synthetic data and should not be treated as real-world
performance. They only prove that the model and pipeline can learn the intended
feature/label structure.
