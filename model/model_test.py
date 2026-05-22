from pathlib import Path
import numpy as np
import librosa
import tensorflow as tf
from librosa import feature

# =========================
# CONFIG
# =========================

TEST_DIR=Path("test")

MODEL_PATH= "../../../PycharmProjects/FallDetection/model.tflite"

SR=16000

N_MELS=64
MAX_LEN=64

WINDOW_SIZE=0.5
HOP_SIZE=0.1

SILENCE_THRESHOLD=1e-4


# =========================
# LOAD MODEL
# =========================

interpreter=tf.lite.Interpreter(
    model_path=MODEL_PATH
)

interpreter.allocate_tensors()

input_details=interpreter.get_input_details()
output_details=interpreter.get_output_details()


# =========================
# FEATURE EXTRACTION
# =========================

def extract_windows(path):

    audio,sr=librosa.load(
        path,
        sr=SR
    )

    window_samples=int(
        WINDOW_SIZE*sr
    )

    hop_samples=int(
        HOP_SIZE*sr
    )

    windows=[]

    for start in range(
        0,
        len(audio)-window_samples,
        hop_samples
    ):

        segment=audio[
            start:start+window_samples
        ]

        energy=np.mean(
            segment**2
        )

        if energy<SILENCE_THRESHOLD:
            continue

        mel=feature.melspectrogram(
            y=segment,
            sr=sr,
            n_mels=N_MELS,
            power=2.0
        )

        log_mel=librosa.power_to_db(
            mel,
            ref=np.max
        )

        if log_mel.shape[1]<MAX_LEN:

            pad=MAX_LEN-log_mel.shape[1]

            log_mel=np.pad(
                log_mel,
                ((0,0),(0,pad))
            )

        else:

            log_mel=log_mel[:,:MAX_LEN]

        windows.append(
            log_mel.astype(np.float32)
        )

    return np.array(
        windows
    )[...,np.newaxis]


# =========================
# PREDICTION
# =========================

def predict_windows(windows):

    preds=[]

    for w in windows:

        x=np.expand_dims(
            w,
            axis=0
        )

        interpreter.set_tensor(
            input_details[0]["index"],
            x
        )

        interpreter.invoke()

        pred=interpreter.get_tensor(
            output_details[0]["index"]
        )[0][0]

        preds.append(pred)

    return np.array(preds)


# =========================
# BURST DETECTION
# =========================

def detect_fall(preds):

    threshold=0.70
    required=3

    count=0

    for p in preds:

        if p>threshold:
            count+=1
        else:
            count=0

        if count>=required:
            return True

    return False


# =========================
# TEST
# =========================

results=[]

for label in [
    "fall",
    "non_fall"
]:

    folder=TEST_DIR/label

    for wav in folder.glob("*.wav"):

        windows=extract_windows(
            wav
        )

        if len(windows)==0:
            continue

        preds=predict_windows(
            windows
        )

        pred=detect_fall(
            preds
        )

        results.append({

            "file":wav.name,

            "true_label":
                1 if label=="fall" else 0,

            "prediction":
                int(pred),

            "max_prob":
                float(np.max(preds)),

            "mean_prob":
                float(np.mean(preds))
        })


# =========================
# RESULTS
# =========================

y_true=np.array([
    r["true_label"]
    for r in results
])

y_pred=np.array([
    r["prediction"]
    for r in results
])

acc=np.mean(
    y_true==y_pred
)

print(
    "\n===== RESULTS ====="
)

for r in results:
    print(r)

print(
    f"Accuracy: {acc*100:.2f}%"
)