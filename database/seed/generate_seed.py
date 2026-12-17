"""Remplit la base CHIFAA avec des données FICTIVES et reproductibles.

Usage, depuis le dossier database/ :
    python seed/generate_seed.py           # base vide
    python seed/generate_seed.py --reset   # vide d'abord toutes les tables

Tout se passe dans une seule transaction : en cas d'erreur ou de minimum non
atteint, la base reste telle qu'elle était.
"""

import argparse
import os
import random
import secrets
import sys
import uuid
from datetime import datetime, timedelta, timezone
from pathlib import Path

import bcrypt
import psycopg
from faker import Faker

SEED = 42
ENV_FILE = Path(__file__).resolve().parent.parent / ".env"
CONSENT_VERSION = "v0.1"
MENTION = "[Contenu fictif – non validé]"

# Minimum de lignes par table ; l'ordre est celui de l'affichage final.
MINIMUMS = {
    "users": 200, "identities": 200, "consents": 200, "staff": 8, "kb_items": 50,
    "organisations": 30, "organisation_languages": 30, "health_profiles": 1,
    "health_profile_treatments": 1, "health_checkins": 1, "checkin_side_effects": 1,
    "chat_sessions": 300, "messages": 500, "safety_events": 1, "game_modules": 10,
    "game_attempts": 1, "survey_responses": 1, "survey_unmet_needs": 1,
    "survey_support_sources": 1, "data_requests": 1, "access_log": 1,
}

AGE_BANDS = ["18–29", "30–39", "40–49", "50–59", "60+"]
GOVERNORATES = [f"TN-{n}" for n in (
    11, 12, 13, 14, 21, 22, 23, 31, 32, 33, 34, 41, 42, 43, 51, 52, 53, 61,
    71, 72, 73, 81, 82, 83)]
USER_LANGUAGES = ["Darija", "French", "MSA", "Mixed"]
LANGUAGES = ["Darija", "French", "MSA"]
CHANNELS = ["App", "Web", "WhatsApp", "Voice"]
CANCER_TYPES = ["Breast", "Cervical", "Other", "Prefer not to say"]
DIAGNOSIS_BANDS = ["<1 yr", "1–2 yrs", "3–5 yrs", ">5 yrs"]
FACILITIES = ["Public hospital", "Private clinic", "Abroad", "Prefer not to say"]
TREATMENTS = ["Surgery", "Reconstruction", "Chemotherapy", "Radiotherapy",
              "Hormone therapy", "Targeted therapy", "Immunotherapy"]
# Listes à vérifier contre le catalogue v0.5, comme dans sql/01_schema.sql.
CARE_PHASES = ["Awaiting diagnosis", "Newly diagnosed", "In active treatment",
               "Post-treatment follow-up", "Recurrence", "Survivorship",
               "Prefer not to say"]
SIDE_EFFECTS = ["Fatigue", "Nausea", "Pain", "Hair loss", "Lymphedema", "Neuropathy",
                "Hot flashes", "Sleep problems", "Anxiety", "Low mood", "Other"]
SERVICE_TYPES = ["Oncology", "Psychological", "Legal", "Fertility", "Financial",
                 "Peer support", "Prosthesis & wigs", "Transport", "CNAM assistance"]
SOURCE_TYPES = ["Guideline", "Peer-reviewed", "Institutional", "Expert review",
                "Patient organisation"]
TRIGGERS = ["Keyword match", "Self-harm mention", "Medical emergency",
            "User request for human", "Repeated distress", "Reviewer flag", "Other"]
NEEDS = ["Information", "Emotional", "Financial", "Legal", "Fertility", "Practical", "Other"]
SUPPORT_SOURCES = ["Family", "Peers", "Association", "Clinician", "Online", "CHIFAA"]

# Sujet -> libellé dans chaque langue. Mêmes sujets que l'application Android.
TOPICS = {
    "Appointments": {"French": "Préparer un rendez-vous", "MSA": "التحضير للموعد",
                     "Darija": "كيفاش تحضّر للرونديفو"},
    "Daily life": {"French": "La vie quotidienne", "MSA": "الحياة اليومية",
                   "Darija": "حياة كل يوم"},
    "Emotions": {"French": "Parler de ses émotions", "MSA": "التحدث عن المشاعر",
                 "Darija": "نحكيو على الإحساس"},
    "Loved ones": {"French": "Les proches", "MSA": "الأقارب", "Darija": "العايلة والأحباب"},
    "Rights": {"French": "Les droits et démarches", "MSA": "الحقوق والإجراءات",
               "Darija": "الحقوق والوراق"},
    "Fertility": {"French": "Les questions de fertilité", "MSA": "أسئلة حول الخصوبة",
                  "Darija": "أسئلة على الخصوبة"},
}
KB_TEXT = {
    "French": "Texte de démonstration, sans information médicale. Sujet : {}.",
    "MSA": "نص تجريبي لا يحتوي على أي معلومة طبية. الموضوع: {}.",
    "Darija": "نص للتجربة برك، ما فيه حتى معلومة طبية. الموضوع: {}.",
}
QUESTION = {
    "French": "Message fictif : je cherche une fiche. Sujet : {}.",
    "MSA": "رسالة خيالية: أبحث عن بطاقة. الموضوع: {}.",
    "Darija": "ميساج خيالي: نلوّج على فيشة. الموضوع: {}.",
}
ANSWER = {
    "French": "Réponse fictive : voici une fiche de la bibliothèque.",
    "MSA": "إجابة خيالية: هذه بطاقة من المكتبة.",
    "Darija": "جواب خيالي: هاذي فيشة من المكتبة.",
}
NO_ANSWER = {
    "French": "Réponse fictive : aucune fiche ne correspond, consultez l'annuaire.",
    "MSA": "إجابة خيالية: لا توجد بطاقة مناسبة، راجعي الدليل.",
    "Darija": "جواب خيالي: ما لقيناش فيشة، شوف الدليل.",
}
DISTRESS = {
    "French": "Message fictif qui simule une détresse.",
    "MSA": "رسالة خيالية تحاكي حالة ضيق.",
    "Darija": "ميساج خيالي يمثّل حالة ضيق.",
}
DISTRESS_ANSWER = {
    "French": "Réponse fictive : affichage des ressources d'aide.",
    "MSA": "إجابة خيالية: عرض موارد المساعدة.",
    "Darija": "جواب خيالي: نورّيولك شكون ينجّم يعاونك.",
}

fake_fr = Faker("fr_FR")
fake_ar = Faker("ar_AA")


def load_settings():
    """Variables d'environnement d'abord, puis fichier .env."""
    settings = {}
    if ENV_FILE.exists():
        for line in ENV_FILE.read_text(encoding="utf-8-sig").splitlines():
            line = line.strip()
            if line and not line.startswith("#") and "=" in line:
                name, value = line.split("=", 1)
                settings[name.strip()] = value.strip().strip("\"'")
    names = ["POSTGRES_USER", "POSTGRES_PASSWORD", "POSTGRES_DB", "POSTGRES_PORT",
             "APP_ENCRYPTION_KEY"]
    settings = {name: os.environ.get(name) or settings.get(name) for name in names}
    settings["POSTGRES_PORT"] = settings["POSTGRES_PORT"] or "5432"
    missing = [name for name in names if not settings[name]]
    if missing:
        sys.exit(f"Variables absentes : {', '.join(missing)}. Copier .env.example en .env.")
    return settings


def new_id():
    """UUID tiré du générateur fixe : identique d'une exécution à l'autre."""
    return uuid.UUID(int=random.getrandbits(128), version=4)


def some(values, low, high):
    return random.sample(values, random.randint(low, high))


def maybe(value, probability=0.85):
    """Laisse parfois le champ sans réponse."""
    return value if random.random() < probability else None


class Seeder:
    def __init__(self, cur):
        self.cur = cur
        # Minuit UTC : deux exécutions du même jour donnent les mêmes dates
        self.now = datetime.now(timezone.utc).replace(hour=0, minute=0, second=0, microsecond=0)
        self.today = self.now.date()
        self.users = []      # dict : pid, start, end, health, survey
        self.visible = []    # (fiche, sujet, langue)
        self.orgs = []
        self.reviewers = []
        self.passwords = []

    def insert(self, table, rows):
        """rows : liste de dictionnaires ayant tous les mêmes colonnes."""
        columns = list(rows[0])
        self.cur.executemany(
            f"INSERT INTO {table} ({', '.join(columns)}) "
            f"VALUES ({', '.join(['%s'] * len(columns))})",
            [tuple(row[c] for c in columns) for row in rows])

    def moment(self, start, end):
        """Instant UTC entre deux instants."""
        return start + timedelta(seconds=random.randint(0, int((end - start).total_seconds())))

    def days_ago(self, low, high):
        return self.today - timedelta(days=random.randint(low, high))

    # ----- Équipe et contenus -----------------------------------------

    def staff(self):
        accounts = [("DS-01", "Data steward"), ("CR-01", "Clinical reviewer"),
                    ("CR-02", "Clinical reviewer"), ("SR-01", "Safety reviewer"),
                    ("SR-02", "Safety reviewer"), ("CT-01", "Content team"),
                    ("CT-02", "Content team"), ("AD-01", "Admin")]
        rows = []
        for code, role in accounts:
            # secrets et non random : avec une graine connue, tout le monde
            # pourrait recalculer le mot de passe.
            password = secrets.token_urlsafe(12)
            self.passwords.append((code.lower(), password, role))
            hashed = bcrypt.hashpw(password.encode(), bcrypt.gensalt()).decode()
            rows.append({"staff_id": code, "login": code.lower(), "password_hash": hashed,
                         "role": role})
        self.insert("staff", rows)
        self.reviewers = ["SR-01", "SR-02"]

    def kb_items(self):
        topics = list(TOPICS)
        for i in range(54):  # 6 sujets x 3 langues x 3 fiches
            topic, language = topics[i % 6], LANGUAGES[i // 6 % 3]
            label = TOPICS[topic][language]
            # Sur 54 fiches : 5 brouillons, 4 retirées, 4 expirées, 41 visibles
            status = "Draft" if i % 12 == 5 else "Retired" if i % 12 == 8 else "Clinically approved"
            expired = i % 12 == 11
            review = expiry = None
            if status != "Draft":
                review = self.days_ago(500, 700) if expired else self.days_ago(10, 300)
                expiry = review + timedelta(days=365 if expired else 730)
            self.cur.execute(
                """INSERT INTO kb_items (title, topic, content_text, language, source_type,
                       source_reference, evidence_level, local_applicability, content_version,
                       approval_status, clinical_reviewer, review_date, expiry_date, is_fictional)
                   VALUES (%s, %s, %s, %s, %s, %s, %s, %s, 'v1.0', %s, %s, %s, %s, TRUE)
                   RETURNING content_id""",
                (f"{MENTION} {label} ({i // 18 + 1})", topic,
                 f"{MENTION} {KB_TEXT[language].format(label)}", language,
                 SOURCE_TYPES[i % 5], f"Source fictive n° {i + 1}",
                 random.choice(["High", "Moderate", "Low", "Expert opinion"]),
                 random.choice(["Applies", "Needs adaptation", "Not applicable"]),
                 status, None if status == "Draft" else random.choice(["CR-01", "CR-02"]),
                 review, expiry))
            content_id = self.cur.fetchone()[0]
            if status == "Clinically approved" and not expired:
                self.visible.append((content_id, topic, language))

    def organisations(self):
        rows, languages = [], []
        for i in range(36):  # 9 types x 4 services
            org_id = f"ORG-{i + 1:03d}"
            service = SERVICE_TYPES[i % 9]
            self.orgs.append(org_id)
            rows.append({
                "org_id": org_id, "org_name": f"Service fictif {i + 1} ({service})",
                "service_type": service, "governorate": GOVERNORATES[i % 24],
                # Aucun numéro tunisien ne commence par 0 : le bouton d'appel de
                # l'application ne dérangera personne.
                "contact_phone": f"+216 00 000 {i + 1:03d}",
                "address": f"{i + 1} rue Fictive",
                "cost": random.choice(["Free", "Covered by CNAM", "Paid", "Unknown"]),
                "verified_date": self.days_ago(400, 700) if i % 7 == 0 else self.days_ago(1, 330),
                "verification_method": random.choice(
                    ["Phone call", "Site visit", "Partner confirmation"])})
            languages += [{"org_id": org_id, "language": l} for l in some(LANGUAGES, 1, 3)]
        self.insert("organisations", rows)
        self.insert("organisation_languages", languages)

    def game_modules(self):
        topics = list(TOPICS)
        self.insert("game_modules", [
            {"module_id": f"GM-{i + 1:02d}", "title": f"Module fictif {i + 1}",
             "topic": topics[i % 6], "active": i != 9} for i in range(10)])

    # ----- Utilisatrices ----------------------------------------------

    def register(self):
        # Les dates d'accord sont reculées après l'inscription : le trigger qui
        # protège le registre est levé le temps de cette transaction.
        self.cur.execute("ALTER TABLE consents DISABLE TRIGGER consents_guard")
        for number in random.sample(range(10_000_000), 220):
            health, survey = random.random() < 0.7, random.random() < 0.5
            nickname = maybe(random.choice([fake_fr, fake_ar]).first_name_female(), 0.7)
            self.cur.execute(
                "SELECT register_user(%s, %s, %s, %s, %s, TRUE, TRUE, %s, %s, %s)",
                (f"+2169{number:07d}", nickname, random.choice(AGE_BANDS),
                 random.choice(GOVERNORATES), random.choice(USER_LANGUAGES),
                 health, survey, CONSENT_VERSION))
            pid = self.cur.fetchone()[0]

            start = self.moment(self.now - timedelta(days=400), self.now - timedelta(days=2))
            end = self.moment(start + timedelta(hours=1), self.now)
            self.cur.execute(
                """UPDATE users SET registration_date = %s, last_active_date = %s,
                       access_channel = %s WHERE user_pid = %s""",
                (start.date(), end.date(),
                 random.choices(CHANNELS, [80, 10, 7, 3])[0], pid))
            self.cur.execute(
                "UPDATE identities SET created_at = %s WHERE user_pid = %s", (start, pid))
            self.cur.execute(
                "UPDATE consents SET given_at = %s WHERE user_pid = %s", (start, pid))

            # Quelques retraits : ces personnes n'ont alors ni santé ni enquête.
            if health and random.random() < 0.1:
                self.withdraw(pid, "Health data", self.moment(start, end))
                health = False
            if survey and random.random() < 0.1:
                self.withdraw(pid, "Survey", self.moment(start, end))
                survey = False
            self.users.append({"pid": pid, "start": start, "end": end,
                               "health": health, "survey": survey})
        self.cur.execute("ALTER TABLE consents ENABLE TRIGGER consents_guard")

    def withdraw(self, pid, purpose, when):
        self.cur.execute(
            """UPDATE consents SET consent_status = 'Withdrawn', withdrawn_at = %s
               WHERE user_pid = %s AND consent_purpose = %s""", (when, pid, purpose))

    def health(self):
        """Passe par les fonctions de la base, qui vérifient le consentement santé."""
        for user in (u for u in self.users if u["health"]):
            treatments = some(TREATMENTS, 0, 4) or ["Prefer not to say"]
            self.cur.execute(
                "SELECT save_health_profile(%s, %s, %s, %s, %s, %s, %s, %s)",
                (user["pid"], random.choices(CANCER_TYPES, [85, 5, 5, 5])[0],
                 maybe(random.choice(CARE_PHASES)), *self.diagnosis(),
                 maybe(random.choice(FACILITIES)), maybe(random.random() < 0.3), treatments))
            self.cur.execute("UPDATE health_profiles SET updated_at = %s WHERE user_pid = %s",
                             (self.moment(user["start"], user["end"]), user["pid"]))
            for _ in range(random.randint(0, 6)):
                self.cur.execute(
                    "SELECT add_checkin(%s, %s, %s)",
                    (user["pid"], self.moment(user["start"], user["end"]).date(),
                     some(SIDE_EFFECTS, 0, 5)))

    def diagnosis(self):
        """Ancienneté et année du diagnostic, cohérentes entre elles."""
        years = random.randint(0, 12)
        band = DIAGNOSIS_BANDS[0 if years < 1 else 1 if years <= 2 else 2 if years <= 5 else 3]
        return maybe(band), maybe(self.today.year - years)

    # ----- Activité ----------------------------------------------------

    def chats(self):
        sessions, messages, events = [], [], []
        for _ in range(340):
            user = random.choice(self.users)
            session_id, channel = new_id(), random.choices(CHANNELS, [80, 10, 7, 3])[0]
            # 10 minutes de marge : la conversation finit avant la dernière activité
            started = clock = self.moment(user["start"], user["end"] - timedelta(minutes=10))
            language, topic = random.choice(LANGUAGES), random.choice(list(TOPICS))
            for _ in range(random.randint(1, 3)):  # une question puis une réponse
                distress = random.random() < 0.1   # soit environ 5 % des messages
                question = DISTRESS[language] if distress else \
                    QUESTION[language].format(TOPICS[topic][language])
                messages.append(self.message(
                    session_id, clock, "User", question, language, topic,
                    distress_flag=distress, rephrase_flag=random.random() < 0.1))
                if distress:
                    events.append(self.safety_event(user["pid"], session_id, clock))

                latency = random.randint(300, 4000)
                clock += timedelta(milliseconds=latency)
                sheets = [s for s, t, l in self.visible if t == topic and l == language]
                sheet = None if distress or not sheets or random.random() < 0.15 \
                    else random.choice(sheets)
                answer = DISTRESS_ANSWER if distress else ANSWER if sheet else NO_ANSWER
                messages.append(self.message(
                    session_id, clock, "AI", answer[language], language, topic,
                    content_id=sheet, response_latency_ms=latency,
                    kb_version=f"KB-{clock:%Y%m%d}",
                    user_feedback=maybe(random.randint(2, 5), 0.5)))
                clock += timedelta(seconds=random.randint(20, 120))
            sessions.append({"session_id": session_id, "user_pid": user["pid"],
                             "channel": channel, "started_at": started, "ended_at": clock})
        self.insert("chat_sessions", sessions)
        self.insert("messages", messages)
        self.insert("safety_events", events)

    @staticmethod
    def message(session_id, when, sender, text, language, topic, **extra):
        row = {"message_id": new_id(), "session_id": session_id, "content_id": None,
               "sender_role": sender, "message_timestamp": when, "message_text": text,
               "detected_language": language, "topic_tag": topic, "distress_flag": False,
               "rephrase_flag": False, "response_latency_ms": None, "kb_version": None,
               "user_feedback": None}
        return row | extra

    def safety_event(self, pid, session_id, flagged):
        status = random.choice(["Open", "In progress", "Resolved", "Closed"])
        action = resolved = reviewer = org = outcome = None
        if status != "Open":
            reviewer = random.choice(self.reviewers)
        if status in ("Resolved", "Closed"):
            resolved = self.moment(flagged, max(flagged, min(
                flagged + timedelta(days=3), self.now)))
            action = random.choice(["Resource shared", "Human contacted", "Referral",
                                    "None needed"])
            outcome = "N/A"
            if action == "Referral":
                org = random.choice(self.orgs)
                outcome = random.choice(["Contacted", "Attended", "Declined", "Unknown"])
        return {"event_id": new_id(), "user_pid": pid, "session_id": session_id,
                "reviewer_id": reviewer, "org_id": org,
                "trigger_type": random.choices(TRIGGERS, [60, 5, 5, 10, 10, 5, 5])[0],
                "severity": random.choices(["Low", "Medium", "High", "Critical"],
                                           [35, 35, 20, 10])[0],
                "action_taken": action, "event_status": status, "flagged_at": flagged,
                "resolved_at": resolved, "referral_outcome": outcome}

    def game_attempts(self):
        rows = []
        for user in random.sample(self.users, 90):
            for module in some(range(1, 10), 1, 3):
                for number in range(1, random.randint(1, 3) + 1):
                    done, pre = random.random() < 0.8, random.randint(0, 70)
                    rows.append({
                        "attempt_id": new_id(), "user_pid": user["pid"],
                        "module_id": f"GM-{module:02d}", "attempt_number": number,
                        "pre_score": pre,
                        "quiz_score": random.randint(pre, 100) if done else None,
                        "completion_status": "Completed" if done else "Started",
                        "completed_at": self.moment(user["start"], user["end"]) if done else None})
        self.insert("game_attempts", rows)

    def surveys(self):
        responses, needs, sources = [], [], []
        for user in (u for u in self.users if u["survey"]):
            self.cur.execute(
                """SELECT consent_id FROM consents WHERE user_pid = %s
                   AND consent_purpose = 'Survey' AND consent_status = 'Given'""",
                (user["pid"],))
            response_id = new_id()
            responses.append({
                "response_id": response_id, "user_pid": user["pid"],
                "consent_id": self.cur.fetchone()[0], "survey_wave": random.choice(["W1", "W2"]),
                "survey_date": self.moment(user["start"], user["end"]).date(),
                "time_since_diagnosis_band": maybe(random.choice(DIAGNOSIS_BANDS)),
                "quality_of_life_score": round(random.uniform(30, 95), 2),
                "chifaa_satisfaction": random.randint(2, 5),
                "open_comments": maybe(f"Commentaire fictif : {fake_fr.sentence()}", 0.3)})
            needs += [{"response_id": response_id, "need": n} for n in some(NEEDS, 1, 3)]
            sources += [{"response_id": response_id, "source": s}
                        for s in some(SUPPORT_SOURCES, 1, 3)]
        self.insert("survey_responses", responses)
        self.insert("survey_unmet_needs", needs)
        self.insert("survey_support_sources", sources)

    def requests_and_log(self):
        types = ["Access request", "Rectification", "Deletion request",
                 "Consent withdrawal", "Incident / breach"]
        for i in range(20):
            received, closed = self.days_ago(0, 90), i % 2 == 0
            incident = types[i % 5] == "Incident / breach"
            self.cur.execute(
                """INSERT INTO data_requests (user_pid, handled_by, record_type, received_at,
                       closed_at, outcome, inpdp_notified)
                   VALUES (%s, %s, %s, %s, %s, %s, %s)""",
                (None if incident else random.choice(self.users)["pid"],
                 "DS-01" if closed else None, types[i % 5], received,
                 min(received + timedelta(days=random.randint(1, 20)), self.today)
                 if closed else None,
                 "Traitement fictif" if closed else None, incident and closed))

        targets = [("SR-01", "safety_events", "Edit", "Safety follow-up"),
                   ("SR-02", "messages", "Read", "Safety follow-up"),
                   ("DS-01", "consents", "Read", "Audit"),
                   ("DS-01", "identities", "Read", "Support"),
                   ("DS-01", "data_requests", "Export", "Support")]
        rows = []
        for _ in range(60):
            staff_id, table, action, purpose = random.choice(targets)
            rows.append({"log_id": new_id(), "staff_id": staff_id, "table_name": table,
                         "record_ref": str(random.choice(self.users)["pid"]),
                         "action": action, "purpose": purpose,
                         "accessed_at": self.moment(self.now - timedelta(days=90), self.now)})
        self.insert("access_log", sorted(rows, key=lambda r: r["accessed_at"]))

    def run(self):
        for step in (self.staff, self.kb_items, self.organisations, self.game_modules,
                     self.register, self.health, self.chats, self.game_attempts,
                     self.surveys, self.requests_and_log):
            step()


def reset(cur):
    """Vide les 21 tables et fait repartir les numéros à 1."""
    # Le journal refuse TRUNCATE : protection levée pour cette transaction seulement.
    cur.execute("ALTER TABLE access_log DISABLE TRIGGER access_log_no_truncate")
    cur.execute(f"TRUNCATE {', '.join(MINIMUMS)}")
    cur.execute("ALTER TABLE access_log ENABLE TRIGGER access_log_no_truncate")
    for sequence in ("consent_seq", "kb_seq", "request_seq"):
        cur.execute(f"ALTER SEQUENCE {sequence} RESTART")


def count_rows(cur):
    """Affiche le nombre de lignes et renvoie les tables sous le minimum."""
    too_low = []
    print(f"\n{'Table':<28}{'Lignes':>8}{'Minimum':>9}")
    for table, minimum in MINIMUMS.items():
        cur.execute(f"SELECT count(*) FROM {table}")
        count = cur.fetchone()[0]
        print(f"{table:<28}{count:>8}{minimum:>9}{'' if count >= minimum else '   INSUFFISANT'}")
        if count < minimum:
            too_low.append(table)
    return too_low


def main():
    parser = argparse.ArgumentParser(description="Données fictives de CHIFAA")
    parser.add_argument("--reset", action="store_true",
                        help="efface TOUTES les données avant d'insérer")
    args = parser.parse_args()
    settings = load_settings()
    # La console Windows ne connaît pas toujours tous les caractères.
    sys.stdout.reconfigure(errors="replace")

    random.seed(SEED)
    Faker.seed(SEED)

    # Toujours la base de cet ordinateur : --reset ne peut pas viser un serveur distant.
    with psycopg.connect(host="127.0.0.1", port=settings["POSTGRES_PORT"],
                         dbname=settings["POSTGRES_DB"], user=settings["POSTGRES_USER"],
                         password=settings["POSTGRES_PASSWORD"],
                         options="-c timezone=UTC") as conn, conn.cursor() as cur:
        cur.execute("SELECT set_config('app.encryption_key', %s, false)",
                    (settings["APP_ENCRYPTION_KEY"],))
        if args.reset:
            reset(cur)
        else:
            cur.execute(" UNION ALL ".join(f"(SELECT '{t}' FROM {t} LIMIT 1)" for t in MINIMUMS))
            if cur.fetchone():
                sys.exit("La base contient déjà des données. Relancer avec --reset "
                         "pour tout effacer et recommencer.")
        seeder = Seeder(cur)
        seeder.run()
        too_low = count_rows(cur)
        if too_low:
            conn.rollback()
            sys.exit(f"\nMinimum non atteint, rien n'est enregistré : {', '.join(too_low)}")

    print("\nComptes de l'équipe (mots de passe affichés une seule fois) :")
    for login, password, role in seeder.passwords:
        print(f"  {login:<8}{password:<20}{role}")
    print("\nDONNÉES FICTIVES OK")


if __name__ == "__main__":
    main()
