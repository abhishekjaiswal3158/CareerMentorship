# Chatbot + LangGraph Agent LLD

## 1) Goal
Build a chatbot agent with:
- LLM for reasoning
- LangGraph for orchestration
- built-in memory
- RAG for knowledge lookup
- WhatsApp tool for outbound messaging
- free/open model via Ollama or similar

## 2) High-level architecture

```mermaid
flowchart TD
    A[User sends message on WhatsApp] --> B[WhatsApp Webhook / Twilio / Meta API]
    B --> C[FastAPI Backend]
    C --> D[Session Manager]
    D --> E[LangGraph Agent]

    E --> F[Prompt + System Instructions]
    E --> G[LLM Router]
    G --> H{Need tool?}

    H -->|Yes| I[RAG Tool]
    H -->|Yes| J[WhatsApp Send Tool]
    H -->|No| K[Direct LLM Answer]

    I --> L[Vector DB / FAISS / Chroma]
    L --> M[Knowledge Base Docs + FAQs]

    J --> N[Twilio WhatsApp API]

    I --> O[Tool Result]
    J --> O
    K --> P[Final Response]
    O --> P

    P --> Q[Memory Store]
    Q --> R[Conversation History / Summary]
    P --> C
    C --> B
    B --> A
```

## 3) Where this should be built
The actual chatbot logic should live in a backend service, not in the frontend or inside WhatsApp directly.

Recommended place:
- Python backend service
- FastAPI or Flask
- LangGraph for agent workflow
- Ollama for local/free LLM
- RAG with FAISS or Chroma
- WhatsApp API integration via Twilio or Meta API

Typical project structure:

```text
chatbot-agent/
├── app/
│   ├── api/
│   │   └── chat_routes.py
│   ├── agent/
│   │   ├── graph.py
│   │   ├── state.py
│   │   ├── tools.py
│   │   └── prompt.py
│   ├── llm/
│   │   └── ollama_client.py
│   ├── memory/
│   │   ├── session_store.py
│   │   └── summary_store.py
│   ├── rag/
│   │   ├── embeddings.py
│   │   ├── vector_store.py
│   │   └── retriever.py
│   ├── whatsapp/
│   │   └── whatsapp_client.py
│   └── main.py
├── docs/
│   └── knowledge_base/
├── requirements.txt
├── .env
└── README.md
```

## 4) Core components

### 4.1 Chat API layer
Receives incoming WhatsApp messages.
Responsibilities:
- parse incoming webhook payload
- identify user/session
- load memory
- send request to LangGraph agent
- return final message to WhatsApp

### 4.2 LangGraph agent
Main orchestrator.
Responsibilities:
- maintain state
- decide if question is answerable directly
- decide if a tool is required
- call RAG or WhatsApp tool
- update memory
- produce final response

Example workflow:
1. User message enters graph
2. Router node decides intent
3. If knowledge question -> call RAG tool
4. If action required -> call WhatsApp send tool
5. Final answer node returns response
6. Memory updated

### 4.3 Memory layer
Memory is needed so the conversation feels natural.
Use:
- short-term memory: last N messages
- long-term memory: summary per user/session
- optional persistent DB: Redis/Postgres

Example memory state:
```python
{
  "user_id": "user_123",
  "session_id": "session_456",
  "messages": [
    {"role": "user", "content": "Hi"},
    {"role": "assistant", "content": "Hello!"}
  ],
  "summary": "User asked about onboarding and pricing."
}
```

### 4.4 RAG (knowledge system)
Use RAG when the answer should come from internal documents, FAQs, policies, manuals, or website content.

Flow:
1. Store docs in `docs/knowledge_base`
2. Chunk docs into sections
3. Generate embeddings
4. Store in FAISS or Chroma
5. At runtime, query vector DB
6. Add top matches to LLM context
7. Generate grounded response

### 4.5 WhatsApp tool
This is a tool, not part of the model logic.
The agent should decide to call it when needed.

Example tool function:
```python
send_whatsapp_message(to, message)
```
It uses:
- Twilio WhatsApp API or Meta API
- message formatting
- retries/error handling

### 4.6 Free/open LLM
Best choice for local/offline setup:
- Ollama + Llama 3 / Mistral / Qwen / Phi

Example usage:
- `ollama run llama3.1`
- connect via OpenAI-compatible endpoint

This is ideal for testing without paying for OpenAI API.

## 5) LangGraph decision pattern
The model should not directly send WhatsApp messages without a tool layer.
It should follow the pattern:

```text
User message
  -> LLM reads prompt and available tools
  -> decides: answer directly OR call search tool OR call send message tool
  -> tool executes API/action
  -> result comes back into graph
  -> LLM creates final response
```

This keeps the system safe and debuggable.

## 6) Recommended technical stack
- Python
- FastAPI
- LangGraph
- LangChain
- Ollama
- FAISS or Chroma
- Redis or Postgres
- Twilio WhatsApp API
- Pydantic for schema validation

## 7) Practical flow

```text
Incoming WhatsApp message
  -> API route receives it
  -> session loaded from Redis/Postgres
  -> LangGraph state initialized with memory
  -> LLM prompt includes:
      - system instructions
      - available tools
      - previous conversation summary
      - knowledge context if needed
  -> tool call occurs if required
  -> final answer generated
  -> response sent back to WhatsApp
  -> memory persisted
```

## 8) Design rule
Use this separation clearly:
- LLM = reasoning
- Tools = actions
- Memory = state
- RAG = document retrieval
- API = communication layer

This is the correct design for an agentic chatbot system.

## 9) Suggested first MVP
Build this first:
1. FastAPI chat endpoint
2. LangGraph agent with memory
3. single `search_knowledge` tool
4. single `send_whatsapp_message` tool
5. local LLM via Ollama
6. simple FAISS vector store

Then expand with:
- user profiles
- database storage
- analytics
- more tools
- multi-agent routing

## 10) Best place to start
Start with:
- `app/agent/graph.py`
- `app/agent/tools.py`
- `app/api/chat_routes.py`
- `app/rag/vector_store.py`
- `app/whatsapp/whatsapp_client.py`

These are the core files that define the real product behavior.

If you want, the next step can be a complete starter implementation with real LangGraph code, Ollama integration, and WhatsApp tool functions.
