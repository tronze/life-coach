#!/usr/bin/env python3
"""Train and validate a small LSTM for LifeCoach recovery-risk prediction.

The script intentionally depends only on numpy and pandas so it can run in the
current project environment without downloading ML frameworks.
"""

from __future__ import annotations

import argparse
import csv
import json
import math
from dataclasses import dataclass
from pathlib import Path
from typing import Dict, Iterable, List, Tuple

import numpy as np
import pandas as pd


FEATURE_COLUMNS = [
    "sleep_hours",
    "stress_score",
    "hrv",
    "resting_heart_rate",
    "heart_rate_average",
    "schedule_density",
    "incomplete_todos",
]
CLASS_NAMES = ["low", "medium", "high"]
WINDOW_DAYS = 14


@dataclass
class Dataset:
    x_train: np.ndarray
    y_train: np.ndarray
    x_val: np.ndarray
    y_val: np.ndarray
    mean: np.ndarray
    std: np.ndarray


class NumpyLstmClassifier:
    def __init__(self, input_size: int, hidden_size: int, num_classes: int, seed: int = 7) -> None:
        rng = np.random.default_rng(seed)
        scale = math.sqrt(1.0 / (input_size + hidden_size))
        concat_size = input_size + hidden_size
        self.input_size = input_size
        self.hidden_size = hidden_size
        self.num_classes = num_classes
        self.params: Dict[str, np.ndarray] = {
            "Wf": rng.normal(0.0, scale, (concat_size, hidden_size)).astype(np.float32),
            "Wi": rng.normal(0.0, scale, (concat_size, hidden_size)).astype(np.float32),
            "Wo": rng.normal(0.0, scale, (concat_size, hidden_size)).astype(np.float32),
            "Wg": rng.normal(0.0, scale, (concat_size, hidden_size)).astype(np.float32),
            "bf": np.zeros(hidden_size, dtype=np.float32),
            "bi": np.zeros(hidden_size, dtype=np.float32),
            "bo": np.zeros(hidden_size, dtype=np.float32),
            "bg": np.zeros(hidden_size, dtype=np.float32),
            "Wy": rng.normal(0.0, math.sqrt(1.0 / hidden_size), (hidden_size, num_classes)).astype(np.float32),
            "by": np.zeros(num_classes, dtype=np.float32),
        }
        self._adam_m = {name: np.zeros_like(value) for name, value in self.params.items()}
        self._adam_v = {name: np.zeros_like(value) for name, value in self.params.items()}
        self._step = 0

    def forward(self, x: np.ndarray) -> Tuple[np.ndarray, List[Dict[str, np.ndarray]]]:
        batch_size, steps, _ = x.shape
        h = np.zeros((batch_size, self.hidden_size), dtype=np.float32)
        c = np.zeros((batch_size, self.hidden_size), dtype=np.float32)
        caches: List[Dict[str, np.ndarray]] = []
        for t in range(steps):
            xt = x[:, t, :]
            z = np.concatenate([xt, h], axis=1)
            f = sigmoid(z @ self.params["Wf"] + self.params["bf"])
            i = sigmoid(z @ self.params["Wi"] + self.params["bi"])
            o = sigmoid(z @ self.params["Wo"] + self.params["bo"])
            g = np.tanh(z @ self.params["Wg"] + self.params["bg"])
            c_prev = c
            h_prev = h
            c = f * c_prev + i * g
            h = o * np.tanh(c)
            caches.append({
                "xt": xt,
                "z": z,
                "f": f,
                "i": i,
                "o": o,
                "g": g,
                "c": c,
                "c_prev": c_prev,
                "h_prev": h_prev,
            })
        logits = h @ self.params["Wy"] + self.params["by"]
        return logits, caches

    def train_batch(self, x: np.ndarray, y: np.ndarray, lr: float, grad_clip: float, class_weights: np.ndarray) -> float:
        logits, caches = self.forward(x)
        probs = softmax(logits)
        batch_size = x.shape[0]
        weights = class_weights[y]
        weights = weights / weights.mean()
        loss = float((-np.log(probs[np.arange(batch_size), y] + 1e-8) * weights).mean())
        grads = {name: np.zeros_like(value) for name, value in self.params.items()}

        dlogits = probs
        dlogits[np.arange(batch_size), y] -= 1.0
        dlogits *= weights[:, None]
        dlogits /= batch_size

        last_h = np.tanh(caches[-1]["c"]) * caches[-1]["o"]
        grads["Wy"] = last_h.T @ dlogits
        grads["by"] = dlogits.sum(axis=0)
        dh_next = dlogits @ self.params["Wy"].T
        dc_next = np.zeros((batch_size, self.hidden_size), dtype=np.float32)

        for cache in reversed(caches):
            c = cache["c"]
            c_prev = cache["c_prev"]
            f = cache["f"]
            i = cache["i"]
            o = cache["o"]
            g = cache["g"]
            z = cache["z"]
            tanh_c = np.tanh(c)

            do = dh_next * tanh_c
            dc = dh_next * o * (1.0 - tanh_c * tanh_c) + dc_next
            df = dc * c_prev
            di = dc * g
            dg = dc * i
            dc_next = dc * f

            df_pre = df * f * (1.0 - f)
            di_pre = di * i * (1.0 - i)
            do_pre = do * o * (1.0 - o)
            dg_pre = dg * (1.0 - g * g)

            grads["Wf"] += z.T @ df_pre
            grads["Wi"] += z.T @ di_pre
            grads["Wo"] += z.T @ do_pre
            grads["Wg"] += z.T @ dg_pre
            grads["bf"] += df_pre.sum(axis=0)
            grads["bi"] += di_pre.sum(axis=0)
            grads["bo"] += do_pre.sum(axis=0)
            grads["bg"] += dg_pre.sum(axis=0)

            dz = (
                df_pre @ self.params["Wf"].T
                + di_pre @ self.params["Wi"].T
                + do_pre @ self.params["Wo"].T
                + dg_pre @ self.params["Wg"].T
            )
            dh_next = dz[:, self.input_size:]

        for grad in grads.values():
            np.clip(grad, -grad_clip, grad_clip, out=grad)
        self._adam_update(grads, lr)
        return float(loss)

    def predict_proba(self, x: np.ndarray) -> np.ndarray:
        logits, _ = self.forward(x)
        return softmax(logits)

    def save(self, path: Path) -> None:
        path.parent.mkdir(parents=True, exist_ok=True)
        np.savez_compressed(
            path,
            input_size=np.array([self.input_size], dtype=np.int32),
            hidden_size=np.array([self.hidden_size], dtype=np.int32),
            num_classes=np.array([self.num_classes], dtype=np.int32),
            **self.params,
        )

    def _adam_update(self, grads: Dict[str, np.ndarray], lr: float) -> None:
        self._step += 1
        beta1 = 0.9
        beta2 = 0.999
        eps = 1e-8
        for name, grad in grads.items():
            self._adam_m[name] = beta1 * self._adam_m[name] + (1.0 - beta1) * grad
            self._adam_v[name] = beta2 * self._adam_v[name] + (1.0 - beta2) * (grad * grad)
            m_hat = self._adam_m[name] / (1.0 - beta1 ** self._step)
            v_hat = self._adam_v[name] / (1.0 - beta2 ** self._step)
            self.params[name] -= lr * m_hat / (np.sqrt(v_hat) + eps)


def sigmoid(x: np.ndarray) -> np.ndarray:
    return 1.0 / (1.0 + np.exp(-np.clip(x, -40.0, 40.0)))


def softmax(logits: np.ndarray) -> np.ndarray:
    shifted = logits - logits.max(axis=1, keepdims=True)
    exp = np.exp(shifted)
    return exp / exp.sum(axis=1, keepdims=True)


def synthetic_dataframe(samples: int, seed: int) -> pd.DataFrame:
    rng = np.random.default_rng(seed)
    rows = []
    users = max(50, samples // 20)
    days_per_user = WINDOW_DAYS + 21
    for user_idx in range(users):
        user_id = f"synthetic-{user_idx:05d}"
        base_sleep = rng.normal(7.1, 0.55)
        base_hrv = rng.normal(48.0, 9.0)
        base_resting = rng.normal(64.0, 6.0)
        fatigue = rng.uniform(0.15, 0.45)
        schedule_pressure = rng.uniform(0.0, 1.0)
        start_date = pd.Timestamp("2026-01-01")
        for day in range(days_per_user):
            schedule_density = int(np.clip(rng.poisson(1.2 + 2.0 * schedule_pressure + 1.1 * fatigue), 0, 8))
            incomplete_todos = int(np.clip(rng.poisson(1.0 + schedule_density * 0.42 + 1.2 * fatigue), 0, 8))
            sleep = base_sleep - 0.38 * schedule_density - 0.55 * fatigue + rng.normal(0.0, 0.22)
            sleep = float(np.clip(sleep, 3.5, 9.4))
            hrv = base_hrv - 10.0 * fatigue - 1.55 * schedule_density + rng.normal(0.0, 2.4)
            hrv = float(np.clip(hrv, 12.0, 90.0))
            resting = base_resting + 7.0 * fatigue + 0.72 * schedule_density + rng.normal(0.0, 1.3)
            resting = float(np.clip(resting, 45.0, 95.0))
            heart_rate = resting + rng.normal(11.0, 2.4) + 1.1 * schedule_density
            heart_rate = float(np.clip(heart_rate, 52.0, 130.0))
            stress_score = recovery_score(
                sleep,
                hrv,
                resting,
                heart_rate,
                schedule_density,
                incomplete_todos,
                base_sleep,
                base_hrv,
                base_resting,
            )
            rows.append({
                "user_id": user_id,
                "date": (start_date + pd.Timedelta(days=day)).strftime("%Y-%m-%d"),
                "sleep_hours": sleep,
                "stress_score": stress_score,
                "hrv": hrv,
                "resting_heart_rate": resting,
                "heart_rate_average": heart_rate,
                "schedule_density": schedule_density,
                "incomplete_todos": incomplete_todos,
                "target_level": risk_level(stress_score),
            })
            fatigue = float(np.clip(0.72 * fatigue + 0.055 * schedule_density + (6.4 - sleep) * 0.065 + rng.normal(0.0, 0.035), 0.0, 1.0))
            schedule_pressure = float(np.clip(0.82 * schedule_pressure + rng.normal(0.0, 0.11), 0.0, 1.0))
    return pd.DataFrame(rows)


def recovery_score(
    sleep: float,
    hrv: float,
    resting: float,
    heart_rate: float,
    schedule_density: int,
    incomplete_todos: int,
    base_sleep: float,
    base_hrv: float,
    base_resting: float,
) -> int:
    score = 20.0
    if sleep < 6.0:
        score += 22.0
    if sleep < base_sleep - 1.0:
        score += 16.0
    if hrv < base_hrv * 0.82:
        score += 18.0
    if resting > base_resting + 6.0:
        score += 14.0
    if heart_rate - resting > 24.0:
        score += 8.0
    if schedule_density >= 4:
        score += 14.0
    if incomplete_todos >= 4:
        score += 8.0
    if 7.0 <= sleep <= 8.6:
        score -= 8.0
    return int(np.clip(round(score), 0, 100))


def risk_level(score: int) -> int:
    if score >= 70:
        return 2
    if score >= 45:
        return 1
    return 0


def load_dataframe(csv_path: Path | None, synthetic_samples: int, seed: int) -> pd.DataFrame:
    if csv_path is None:
        return synthetic_dataframe(synthetic_samples, seed)
    df = pd.read_csv(csv_path)
    missing = [column for column in ["user_id", "date", *FEATURE_COLUMNS] if column not in df.columns]
    if missing:
        raise ValueError(f"CSV missing required columns: {missing}")
    if "target_level" not in df.columns:
        df = df.copy()
        df["target_level"] = df.apply(lambda row: risk_level(int(row["stress_score"])), axis=1)
    return df


def make_windows(df: pd.DataFrame) -> Tuple[np.ndarray, np.ndarray]:
    x_items: List[np.ndarray] = []
    y_items: List[int] = []
    for _, user_df in df.sort_values(["user_id", "date"]).groupby("user_id"):
        features = user_df[FEATURE_COLUMNS].astype(np.float32).to_numpy()
        labels = user_df["target_level"].astype(np.int64).to_numpy()
        if len(user_df) <= WINDOW_DAYS:
            continue
        for end in range(WINDOW_DAYS - 1, len(user_df)):
            x_items.append(features[end - WINDOW_DAYS + 1:end + 1])
            y_items.append(int(labels[end]))
    if not x_items:
        raise ValueError("Not enough rows to create 14-day windows.")
    return np.stack(x_items).astype(np.float32), np.array(y_items, dtype=np.int64)


def split_and_normalize(x: np.ndarray, y: np.ndarray, val_ratio: float, seed: int) -> Dataset:
    rng = np.random.default_rng(seed)
    indices = rng.permutation(len(x))
    val_size = max(1, int(len(x) * val_ratio))
    val_idx = indices[:val_size]
    train_idx = indices[val_size:]
    x_train = x[train_idx]
    y_train = y[train_idx]
    x_val = x[val_idx]
    y_val = y[val_idx]
    mean = x_train.reshape(-1, x_train.shape[-1]).mean(axis=0)
    std = x_train.reshape(-1, x_train.shape[-1]).std(axis=0)
    std = np.where(std < 1e-6, 1.0, std)
    return Dataset(
        x_train=((x_train - mean) / std).astype(np.float32),
        y_train=y_train,
        x_val=((x_val - mean) / std).astype(np.float32),
        y_val=y_val,
        mean=mean.astype(np.float32),
        std=std.astype(np.float32),
    )


def train(args: argparse.Namespace) -> None:
    output_dir = Path(args.output_dir)
    output_dir.mkdir(parents=True, exist_ok=True)
    df = load_dataframe(Path(args.csv) if args.csv else None, args.synthetic_samples, args.seed)
    x, y = make_windows(df)
    dataset = split_and_normalize(x, y, args.val_ratio, args.seed)
    model = NumpyLstmClassifier(len(FEATURE_COLUMNS), args.hidden_size, len(CLASS_NAMES), args.seed)
    class_weights = inverse_class_weights(dataset.y_train, len(CLASS_NAMES))

    log_path = output_dir / "training_log.csv"
    with log_path.open("w", newline="") as log_file:
        writer = csv.DictWriter(log_file, fieldnames=["epoch", "train_loss", "val_accuracy", "val_macro_f1"])
        writer.writeheader()
        for epoch in range(1, args.epochs + 1):
            train_loss = run_epoch(
                model,
                dataset.x_train,
                dataset.y_train,
                args.batch_size,
                args.learning_rate,
                args.grad_clip,
                class_weights,
                args.seed + epoch,
            )
            metrics = evaluate(model, dataset.x_val, dataset.y_val)
            writer.writerow({
                "epoch": epoch,
                "train_loss": f"{train_loss:.6f}",
                "val_accuracy": f"{metrics['accuracy']:.6f}",
                "val_macro_f1": f"{metrics['macro_f1']:.6f}",
            })
            if epoch == 1 or epoch % args.log_every == 0 or epoch == args.epochs:
                print(
                    f"epoch={epoch:03d} "
                    f"loss={train_loss:.4f} "
                    f"val_acc={metrics['accuracy']:.4f} "
                    f"val_macro_f1={metrics['macro_f1']:.4f}"
                )

    metrics = evaluate(model, dataset.x_val, dataset.y_val)
    model.save(output_dir / "recovery_lstm.npz")
    metadata = {
        "model_type": "numpy_lstm_classifier",
        "window_days": WINDOW_DAYS,
        "feature_columns": FEATURE_COLUMNS,
        "class_names": CLASS_NAMES,
        "hidden_size": args.hidden_size,
        "normalization": {
            "mean": dataset.mean.tolist(),
            "std": dataset.std.tolist(),
        },
        "data": {
            "source": "synthetic" if args.csv is None else str(args.csv),
            "samples": int(len(x)),
            "train_samples": int(len(dataset.x_train)),
            "validation_samples": int(len(dataset.x_val)),
        },
        "class_weights": class_weights.tolist(),
        "metrics": metrics,
    }
    (output_dir / "metadata.json").write_text(json.dumps(metadata, indent=2, ensure_ascii=False), encoding="utf-8")
    print(json.dumps({"artifact": str(output_dir / "recovery_lstm.npz"), "metrics": metrics}, indent=2))


def run_epoch(
    model: NumpyLstmClassifier,
    x: np.ndarray,
    y: np.ndarray,
    batch_size: int,
    learning_rate: float,
    grad_clip: float,
    class_weights: np.ndarray,
    seed: int,
) -> float:
    rng = np.random.default_rng(seed)
    losses = []
    for batch_idx in batches(rng.permutation(len(x)), batch_size):
        losses.append(model.train_batch(x[batch_idx], y[batch_idx], learning_rate, grad_clip, class_weights))
    return float(np.mean(losses))


def inverse_class_weights(y: np.ndarray, num_classes: int) -> np.ndarray:
    counts = np.bincount(y, minlength=num_classes).astype(np.float32)
    weights = len(y) / np.maximum(counts, 1.0)
    return (weights / weights.mean()).astype(np.float32)


def batches(indices: Iterable[int], batch_size: int) -> Iterable[np.ndarray]:
    indices_array = np.array(list(indices), dtype=np.int64)
    for start in range(0, len(indices_array), batch_size):
        yield indices_array[start:start + batch_size]


def evaluate(model: NumpyLstmClassifier, x: np.ndarray, y: np.ndarray) -> Dict[str, object]:
    probs = model.predict_proba(x)
    pred = probs.argmax(axis=1)
    confusion = np.zeros((len(CLASS_NAMES), len(CLASS_NAMES)), dtype=np.int64)
    for true_label, pred_label in zip(y, pred):
        confusion[int(true_label), int(pred_label)] += 1
    accuracy = float((pred == y).mean())
    f1_scores = []
    for cls in range(len(CLASS_NAMES)):
        tp = confusion[cls, cls]
        fp = confusion[:, cls].sum() - tp
        fn = confusion[cls, :].sum() - tp
        precision = tp / max(tp + fp, 1)
        recall = tp / max(tp + fn, 1)
        f1 = 0.0 if precision + recall == 0 else 2 * precision * recall / (precision + recall)
        f1_scores.append(float(f1))
    return {
        "accuracy": accuracy,
        "macro_f1": float(np.mean(f1_scores)),
        "class_f1": {name: f1_scores[idx] for idx, name in enumerate(CLASS_NAMES)},
        "confusion_matrix": confusion.tolist(),
    }


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser()
    parser.add_argument("--csv", help="Optional real daily-feature CSV.")
    parser.add_argument("--synthetic-samples", type=int, default=5000)
    parser.add_argument("--epochs", type=int, default=35)
    parser.add_argument("--hidden-size", type=int, default=24)
    parser.add_argument("--batch-size", type=int, default=64)
    parser.add_argument("--learning-rate", type=float, default=0.003)
    parser.add_argument("--grad-clip", type=float, default=1.0)
    parser.add_argument("--val-ratio", type=float, default=0.2)
    parser.add_argument("--seed", type=int, default=7)
    parser.add_argument("--log-every", type=int, default=5)
    parser.add_argument("--output-dir", default="model/artifacts")
    return parser.parse_args()


if __name__ == "__main__":
    train(parse_args())
