from pathlib import Path
import numpy as np
import librosa
import tensorflow as tf
from librosa import feature
from sklearn.model_selection import train_test_split
from sklearn.utils import class_weight

DATA_DIR = Path("data")

SR = 16000
N_MELS = 64

WINDOW_SIZE = 0.5
HOP_SIZE = 0.1

MAX_LEN = 64
SILENCE_THRESHOLD = 1e-4

np.random.seed(42)

def random_shift(audio):

    max_shift = int(0.7 * SR)

    shift = np.random.randint(
        -max_shift,
        max_shift
    )

    if shift > 0:
        audio = np.pad(audio,(shift,0))
        audio = audio[:len(audio)]

    elif shift < 0:
        shift = abs(shift)

        audio = np.pad(audio,(0,shift))
        audio = audio[shift:]

    return audio


def extract_windows(path,label):

    audio,sr = librosa.load(
        path,
        sr=SR
    )

    if label==1:
        audio=random_shift(audio)

    clip_duration = len(audio)/sr

    center_start = clip_duration*0.25
    center_end = clip_duration*0.75

    window_samples = int(WINDOW_SIZE*sr)
    hop_samples = int(HOP_SIZE*sr)

    X=[]
    y=[]

    for start in range(
        0,
        len(audio)-window_samples,
        hop_samples
    ):

        segment = audio[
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

        X.append(
            log_mel.astype(np.float32)
        )

        t=start/sr

        if label==1:

            positive=(
                center_start
                <=t
                <=center_end
            )

            y.append(
                1 if positive else 0
            )

        else:
            y.append(0)

    return X,y


X=[]
y=[]

for f in (DATA_DIR/"fall").glob("*.wav"):

    x,labels=extract_windows(
        f,
        1
    )

    X.extend(x)
    y.extend(labels)

for f in (DATA_DIR/"non_fall").glob("*.wav"):

    x,labels=extract_windows(
        f,
        0
    )

    X.extend(x)
    y.extend(labels)


X=np.array(X)
y=np.array(y)

X=X[...,np.newaxis]

print(X.shape)
print(np.mean(y))


X_train,X_test,y_train,y_test=(
    train_test_split(
        X,
        y,
        test_size=0.2,
        stratify=y,
        random_state=42
    )
)

weights=class_weight.compute_class_weight(
    class_weight="balanced",
    classes=np.unique(y_train),
    y=y_train
)

weights={
    i:w
    for i,w in enumerate(weights)
}

model=tf.keras.Sequential([

    tf.keras.layers.Input(
        shape=(64,64,1)
    ),

    tf.keras.layers.Conv2D(
        16,
        3,
        activation="relu",
        padding="same"
    ),
    tf.keras.layers.MaxPooling2D(),

    tf.keras.layers.Conv2D(
        32,
        3,
        activation="relu",
        padding="same"
    ),
    tf.keras.layers.MaxPooling2D(),

    tf.keras.layers.Conv2D(
        64,
        3,
        activation="relu",
        padding="same"
    ),
    tf.keras.layers.MaxPooling2D(),

    tf.keras.layers.GlobalMaxPooling2D(),

    tf.keras.layers.Dense(
        32,
        activation="relu"
    ),

    tf.keras.layers.Dropout(
        0.3
    ),

    tf.keras.layers.Dense(
        1,
        activation="sigmoid"
    )
])

model.compile(
    optimizer=tf.keras.optimizers.Adam(
        3e-4
    ),
    loss="binary_crossentropy",
    metrics=[
        "accuracy",
        tf.keras.metrics.AUC()
    ]
)

model.fit(
    X_train,
    y_train,
    validation_data=(
        X_test,
        y_test
    ),
    epochs=25,
    batch_size=16,
    class_weight=weights
)

converter=tf.lite.TFLiteConverter.from_keras_model(
    model
)

tflite=converter.convert()

with open(
        "../../../PycharmProjects/FallDetection/model.tflite",
    "wb"
) as f:
    f.write(tflite)