# Welcome to Cloud Functions for Firebase for Python!
# To get started, simply uncomment the below code or create your own.
# Deploy with `firebase deploy`

from firebase_functions import https_fn
from firebase_functions.options import set_global_options
from firebase_admin import initialize_app, firestore, messaging

# For cost control, you can set the maximum number of containers that can be
# running at the same time. This helps mitigate the impact of unexpected
# traffic spikes by instead downgrading performance. This limit is a per-function
# limit. You can override the limit for each function using the max_instances
# parameter in the decorator, e.g. @https_fn.on_request(max_instances=5).
set_global_options(max_instances=10)

initialize_app()
db = None

def get_db():
    global db
    if db is None:
        db = firestore.client()
    return db

@https_fn.on_request()
def sos_broadcast(req: https_fn.Request) -> https_fn.Response:
    if req.method != "POST":
        return https_fn.Response("Method Not Allowed", 405)

    data = req.get_json(silent=True)
    if not data:
        return https_fn.Response("Invalid JSON", 400)

    uid = data.get("uid")
    latitude = data.get("latitude")
    longitude = data.get("longitude")
    if uid is None or latitude is None or longitude is None:
        return https_fn.Response("Missing Fields", 400)

    senior = get_db().collection("users").document(uid).get()
    if not senior.exists:
        return https_fn.Response("Missing Senior Profile", 400)
    senior_data = senior.to_dict()
    name = senior_data.get("fullName")

    tokens = []
    for carer in senior_data.get("carers"):
        carer_data = get_db().collection("users").document(carer).get()
        if not carer_data.exists: continue
        token = carer_data.to_dict().get("token")
        if token: tokens.append(token)

    message = messaging.MulticastMessage(
        notification=messaging.Notification(
            title="Fall Detected",
            body=f"{name} has fallen! Click here to see their location."
        ),
        tokens=tokens
    )
    messaging.send_each_for_multicast(message)

    return https_fn.Response("SOS Successfully Broadcasted", 200)