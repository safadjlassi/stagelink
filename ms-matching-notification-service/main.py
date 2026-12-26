import asyncio
import json
import os
from contextlib import asynccontextmanager
from datetime import datetime
from typing import List, Optional
import httpx
import py_eureka_client.eureka_client as eureka_client
from aiokafka import AIOKafkaConsumer
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel

EUREKA_SERVER = os.getenv("EUREKA_SERVER", "http://localhost:8761/eureka/")
APP_NAME = "ms-matching-notification-service"
INSTANCE_PORT = int(os.getenv("INSTANCE_PORT", "8084"))
INSTANCE_HOST = os.getenv("INSTANCE_HOST", "localhost")

USER_SERVICE_URL = os.getenv("USER_SERVICE_URL", "http://localhost:8081")
OFFER_SERVICE_URL = os.getenv("OFFER_SERVICE_URL", "http://localhost:8082")
KAFKA_BOOTSTRAP_SERVERS = os.getenv("KAFKA_BOOTSTRAP_SERVERS", "localhost:9092")

notifications_store: List[dict] = []


async def consume_application_events():
    consumer = AIOKafkaConsumer(
        "application-submitted",
        "application-status-updated",
        bootstrap_servers=KAFKA_BOOTSTRAP_SERVERS,
        group_id="matching-notification-group",
        auto_offset_reset="earliest",
    )
    while True:
        try:
            await consumer.start()
            print("Consommateur Kafka connecté sur 'application-submitted' et 'application-status-updated'")
            break
        except Exception as e:
            print(f"En attente de Kafka ({e})... nouvelle tentative dans 5s")
            await asyncio.sleep(5)

    try:
        async for msg in consumer:
            try:
                topic = msg.topic
                event = json.loads(msg.value.decode("utf-8"))
                print(f"Événement Kafka reçu [{topic}] : {event}")

                offer_id = event.get("offerId")
                student_id = event.get("studentId")
                app_id = event.get("applicationId")

                recruiter_id = 2
                offer_title = f"Offre #{offer_id}"

                async with httpx.AsyncClient(timeout=3.0) as client:
                    resp = await client.get(f"{OFFER_SERVICE_URL}/offers/{offer_id}")
                    if resp.status_code == 200:
                        offer_data = resp.json()
                        recruiter_id = offer_data.get("recruiterId", recruiter_id)
                        offer_title = offer_data.get("title", offer_title)

                if topic == "application-submitted":
                    notif = {
                        "id": len(notifications_store) + 1,
                        "recipientId": recruiter_id,
                        "title": "Nouvelle candidature reçue",
                        "message": f"L'étudiant #{student_id} a postulé à '{offer_title}' (Candidature #{app_id}).",
                        "type": "APPLICATION_SUBMITTED",
                        "read": False,
                        "createdAt": datetime.now().isoformat(),
                    }
                    notifications_store.append(notif)
                    print(f"Notification créée pour recruteur #{recruiter_id}")

                elif topic == "application-status-updated":
                    new_status = event.get("status", "UPDATED")
                    status_label = "acceptée" if new_status == "ACCEPTED" else (
                        "refusée" if new_status == "REJECTED" else f"mise à jour ({new_status})"
                    )
                    notif = {
                        "id": len(notifications_store) + 1,
                        "recipientId": student_id,
                        "title": "Mise à jour de votre candidature",
                        "message": f"Votre candidature #{app_id} pour '{offer_title}' a été {status_label}.",
                        "type": "APPLICATION_STATUS_UPDATED",
                        "read": False,
                        "createdAt": datetime.now().isoformat(),
                    }
                    notifications_store.append(notif)
                    print(f"Notification créée pour étudiant #{student_id} ({new_status})")

            except Exception as err:
                print(f"Erreur traitement événement Kafka : {err}")
    finally:
        await consumer.stop()


@asynccontextmanager
async def lifespan(app: FastAPI):
    await eureka_client.init_async(
        eureka_server=EUREKA_SERVER,
        app_name=APP_NAME,
        instance_port=INSTANCE_PORT,
        instance_host=INSTANCE_HOST,
    )
    kafka_task = asyncio.create_task(consume_application_events())
    yield
    kafka_task.cancel()
    await eureka_client.stop_async()


app = FastAPI(title="StageLink - Matching & Notification Service", lifespan=lifespan)


class MatchRequest(BaseModel):
    studentId: int
    offerId: int


class NotificationRequest(BaseModel):
    recipientId: int
    title: str
    message: str
    type: Optional[str] = "APPLICATION_UPDATE"


@app.get("/health")
def health():
    return {"status": "UP", "service": APP_NAME}


@app.post("/matching/score")
async def compute_matching_score(req: MatchRequest):
    async with httpx.AsyncClient(timeout=3.0) as client:
        student_resp = await client.get(f"{USER_SERVICE_URL}/users/{req.studentId}")
        if student_resp.status_code != 200:
            raise HTTPException(status_code=404, detail="Étudiant introuvable")

        offer_resp = await client.get(f"{OFFER_SERVICE_URL}/offers/{req.offerId}")
        if offer_resp.status_code != 200:
            raise HTTPException(status_code=404, detail="Offre introuvable")

    student_data = student_resp.json()
    offer_data = offer_resp.json()

    student_profile = student_data.get("studentProfile") or {}
    student_skills = {s.strip().lower() for s in student_profile.get("skills", [])}
    required_skills = {s.strip().lower() for s in offer_data.get("requiredSkills", [])}

    if not required_skills:
        score = 100.0
        matched = []
        missing = []
    else:
        matched = sorted(student_skills.intersection(required_skills))
        missing = sorted(required_skills.difference(student_skills))
        score = round((len(matched) / len(required_skills)) * 100, 2)

    return {
        "studentId": req.studentId,
        "offerId": req.offerId,
        "offerTitle": offer_data.get("title"),
        "matchingScore": score,
        "matchedSkills": matched,
        "missingSkills": missing,
    }


@app.get("/matching/student/{student_id}/offers")
async def get_recommended_offers_for_student(student_id: int):
    async with httpx.AsyncClient(timeout=5.0) as client:
        student_resp = await client.get(f"{USER_SERVICE_URL}/users/{student_id}")
        if student_resp.status_code != 200:
            raise HTTPException(status_code=404, detail="Étudiant introuvable")

        offers_resp = await client.get(f"{OFFER_SERVICE_URL}/offers")
        if offers_resp.status_code != 200:
            raise HTTPException(status_code=502, detail="Impossible de récupérer les offres")

    student_profile = student_resp.json().get("studentProfile") or {}
    student_skills = {s.strip().lower() for s in student_profile.get("skills", [])}
    offers = offers_resp.json()

    results = []
    for offer in offers:
        req_skills = {s.strip().lower() for s in offer.get("requiredSkills", [])}
        if not req_skills:
            score = 100.0
            matched, missing = [], []
        else:
            matched = sorted(student_skills.intersection(req_skills))
            missing = sorted(req_skills.difference(student_skills))
            score = round((len(matched) / len(req_skills)) * 100, 2)

        results.append({
            **offer,
            "matchingScore": score,
            "matchedSkills": matched,
            "missingSkills": missing,
        })

    results.sort(key=lambda x: x["matchingScore"], reverse=True)
    return results


@app.post("/notifications", status_code=201)
def send_notification(req: NotificationRequest):
    notif = {
        "id": len(notifications_store) + 1,
        "recipientId": req.recipientId,
        "title": req.title,
        "message": req.message,
        "type": req.type,
        "read": False,
        "createdAt": datetime.now().isoformat(),
    }
    notifications_store.append(notif)
    return notif


@app.get("/notifications/user/{user_id}")
def get_user_notifications(user_id: int):
    return [n for n in notifications_store if n["recipientId"] == user_id]


@app.patch("/notifications/{notif_id}/read")
def mark_notification_as_read(notif_id: int):
    for n in notifications_store:
        if n["id"] == notif_id:
            n["read"] = True
            return n
    raise HTTPException(status_code=404, detail="Notification introuvable")