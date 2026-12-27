# StageLink — Plateforme de gestion des stages et des candidatures

Projet académique réalisé dans le cadre du module **Architecture Logicielle et Microservices** (SESAME — ING4, 2026-2027).

StageLink est une plateforme centralisée mettant en relation **étudiants**, **recruteurs** et **administrateurs** via une architecture microservices hybride (**Java / Spring Boot** et **Python / FastAPI**), conteneurisée avec **Docker Compose**.

---

## Équipe & Répartition

| Membre | Microservices | Responsabilités transversales |
| :--- | :--- | :--- |
| **Guesmi Nada** | `ms-user-service`, `ms-offer-service` | API Gateway (routage, validation JWT, propagation des headers `X-User-Id`, `X-Role`, `X-Company-Id`), Config Server, tests unitaires |
| **Djlassi Safa** | `ms-application-service` | Eureka Server, résilience (OpenFeign, Resilience4j, Circuit Breaker, fallback), règles de candidature, producteur Kafka, tests d'intégration |
| **Adouani Hedia** | `ms-matching-notification-service` | Apache Kafka (`application-events`, consommateur idempotent via `eventId`), observabilité (Actuator, Prometheus, Zipkin), calcul du score de compatibilité |

---

## Architecture & Services

| Composant | Technologie | Port | Rôle |
| :--- | :--- | :---: | :--- |
| **API Gateway** | Spring Cloud Gateway | `9000` | Point d'entrée unique, validation JWT, contrôle des rôles (`401`/`403`), routage dynamique (`lb://...`) |
| **Config Server** | Spring Cloud Config (`native`) | `8888` | Configuration centralisée (`config-repo/application.yml` : secret JWT, seuils Resilience4j, Actuator, Zipkin) |
| **Eureka Server** | Netflix Eureka | `8761` | Annuaire et découverte dynamique des microservices |
| **ms-user-service** | Java / Spring Boot + PostgreSQL (`user_db`) | `8081` | Gestion des utilisateurs, profils, entreprises et authentification (BCrypt + JWT) |
| **ms-offer-service** | Java / Spring Boot + PostgreSQL (`offer_db`) | `8082` | Publication, recherche, clôture et vérification de disponibilité des offres |
| **ms-application-service** | Java / Spring Boot + PostgreSQL (`application_db`) | `8083` | Dépôt des candidatures, unicité `(studentId, offerId)`, transitions de statut, OpenFeign, Resilience4j, producteur Kafka |
| **ms-matching-notification-service** | Python / FastAPI | `8084` | Gestion CV simplifié, calcul du score de compatibilité, consommateur Kafka idempotent (`eventId`), notifications et compteurs globaux |
| **Apache Kafka** | Kafka | `9092` | Broker de messagerie asynchrone (topic `application-events`) |
| **Prometheus** | Prometheus | `9090` | Collecte des métriques exposées sur `/actuator/prometheus` |
| **Zipkin** | Zipkin | `9411` | Traçage distribué des requêtes via `traceId` |

> **Note d'implémentation :** Pour simplifier le déploiement Docker Compose, les modules *CV & Matching* et *Notifications & Analytics* décrits dans le dossier d'architecture Phase 1 ont été regroupés dans un seul service FastAPI (`ms-matching-notification-service`, port `8084`), tout en conservant les mêmes endpoints et le même découplage asynchrone via Kafka.

---

## Communications & Résilience

* **Synchrone critique (`OpenFeign` + `Resilience4j`)** :
  * `ms-application-service` → `ms-offer-service` (`GET /offers/{id}/availability`) : timeout `2s`, Circuit Breaker (`50 %` d'échecs sur `10` appels, attente `10s`). Si indisponible → **`503 Service Unavailable`** (aucune candidature créée).
  * `ms-offer-service` → `ms-user-service` (`GET /companies/{id}`) : si indisponible → **`503 Service Unavailable`** (offre non publiée).
* **Synchrone non critique (Dégradation gracieuse)** :
  * `ms-application-service` → `ms-matching-notification-service` (`GET /matching/score`) : si indisponible ou lent → **fallback**, la candidature est enregistrée avec `score = null` (**`201 Created`**).
* **Asynchrone (`Apache Kafka`)** :
  * `ms-application-service` publie `ApplicationSubmitted` et `ApplicationStatusChanged` sur le topic `application-events`.
  * `ms-matching-notification-service` consomme ces événements de manière **idempotente** (vérification de l'`eventId` avant insertion) pour créer les notifications et mettre à jour les compteurs.

---

## Lancement du projet

### Prérequis
* **Docker** et **Docker Compose** installés.

### Démarrer toute l'architecture
```bash
docker compose up -d --build
