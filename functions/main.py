# Welcome to Cloud Functions for Firebase for Python!
# To get started, simply uncomment the below code or create your own.
# Deploy with `firebase deploy`
from firebase_functions import https_fn
from firebase_functions.options import set_global_options
from firebase_admin import initialize_app, firestore, messaging
import json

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

def result(success: bool = False, message: str = "", success_count: int = 0, failure_count: int = 0, total: int = 0):
    return json.dumps({
        "success": success,
        "message": message,
        "successCount": success_count,
        "failureCount": failure_count,
        "total": total
    })

@https_fn.on_request()
def sos_broadcast(req: https_fn.Request) -> https_fn.Response:
    if req.method != "POST":
        return https_fn.Response(result(message = "Method Not Allowed"), 405, mimetype="application/json")

    data = req.get_json(silent=True)
    if not data:
        return https_fn.Response(result(message = "Invalid JSON"), 400, mimetype="application/json")

    uid = data.get("uid")
    latitude = data.get("latitude")
    longitude = data.get("longitude")
    if uid is None or latitude is None or longitude is None:
        return https_fn.Response(result(message = "Missing Fields"), 400, mimetype="application/json")

    senior = get_db().collection("users").document(uid).get()
    if not senior.exists:
        return https_fn.Response(result(message = "Missing Senior Profile"), 404, mimetype="application/json")
    senior_data = senior.to_dict()
    name = senior_data.get("fullName")

    tokens = []
    for carer in senior_data.get("carers"):
        carer_uid = carer.get("uid")
        if carer_uid is None: continue
        carer_data = get_db().collection("users").document(carer_uid).get()
        if not carer_data.exists: continue
        token = carer_data.to_dict().get("token")
        if token: tokens.append(token)

    message = messaging.MulticastMessage(
        data={
            "type": "SOS",
            "uid": uid,
            "name": name,
            "latitude": str(latitude),
            "longitude": str(longitude)
        },
        android=messaging.AndroidConfig(
            priority="high"
        ),
        tokens=tokens
    )
    response = messaging.send_each_for_multicast(message)

    return https_fn.Response(result(
        True,
        "SOS Successfully Broadcasted",
        response.success_count,
        response.failure_count,
        len(tokens)
    ), 200, mimetype="application/json")