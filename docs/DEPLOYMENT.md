# Deployment Guide — CortexRAG

CortexRAG is designed to run locally in minutes or deploy cleanly to the cloud with **Vercel** (Next.js frontend) and **Render / Google Cloud Run / Railway** (Spring Boot backend).

---

## 1. Local Development

### Backend (Spring Boot 3.4 · Java 21)
```bash
cd backend
export COHERE_API_KEY="your_cohere_api_key_here"
mvn spring-boot:run
```
The API will start on `http://localhost:8080`.

### Frontend (Next.js 15)
```bash
cd frontend
npm install
npm run dev
```
The UI will be available at `http://localhost:3000`.

---

## 2. Docker Compose (Full Stack)

```bash
cp .env.example .env
# Add your COHERE_API_KEY inside .env
docker compose up --build
```
* Frontend: `http://localhost:3000`
* Backend API: `http://localhost:8080/api/health`

---

## 3. Cloud Deployment (Recommended Portfolio Setup)

### Step A: Deploy Spring Boot Backend (Render or Google Cloud Run)
1. Connect this GitHub repository (`PardhuvaSivaSaiGokada/Knowledge-base-RAG`).
2. Set **Root Directory** to `backend` and **Runtime** to **Docker** (uses `backend/Dockerfile`).
3. Configure Environment Variables:
   * `COHERE_API_KEY` = your Cohere key
   * `CORS_ALLOWED_ORIGINS` = `https://your-vercel-app.vercel.app`
   * `PORT` = `8080`
4. Deploy and copy your live backend URL (e.g., `https://cortex-rag-api.onrender.com`).

### Step B: Deploy Next.js Frontend on Vercel
1. Import `PardhuvaSivaSaiGokada/Knowledge-base-RAG` into [Vercel](https://vercel.com/new).
2. Set **Root Directory** to `frontend`.
3. Add Environment Variable:
   * `NEXT_PUBLIC_API_URL` = `https://cortex-rag-api.onrender.com` (your Step A backend URL)
4. Click **Deploy**.
5. Update `CORS_ALLOWED_ORIGINS` on your backend service to match the final Vercel production URL.
