# LifeCoach

LifeCoach is a mobile-first coaching service that uses AI chat to understand a user and help manage schedules, exercise, and health insights.

## Project Structure

- `backend/`: Django 4.2 + DRF API
- `frontend/`: Vite + React mobile web app
- `android/`: Native Android Health Connect client

## Backend

```bash
cd backend
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
python manage.py migrate
python manage.py test
python manage.py runserver
```

Swagger UI is available at:

- `http://localhost:8000/api/docs/`
- `http://localhost:8000/api/schema/`

AI chat uses `OPENAI_API_KEY` when configured. Without a key, the app returns a deterministic local coaching response so development can continue.

## Frontend

Use Node 20.19.4 through nvm, then:

```bash
cd frontend
nvm use 20.19.4
yarn install
yarn dev
```

## Android

Open `android/` in Android Studio and run the `app` configuration on a physical Android device. The Android app is a native Jetpack Compose app inspired by the existing frontend/backend behavior. Authentication and Django API communication are removed; schedules and chat history are stored locally on-device. The only remote call left is the OpenAI API used by the coach chat.

## MCP Guidance

LifeCoach does not need an MCP server for its own in-app AI chat. The backend can safely implement AI actions with explicit server-side pending actions and user confirmation.

MCP becomes useful later if LifeCoach should expose schedules, health insights, or onboarding data as tools to external AI clients such as Claude Desktop, Cursor, or other agent runtimes. For the current product, OpenAI tool/function calling or structured JSON actions inside the backend is simpler and safer.
