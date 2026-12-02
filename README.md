# Ronat Kumar Dhomeja: Projects

[![Tests](https://github.com/dhomejaronat-design/ronat-kumar-dhomeja-projects/actions/workflows/tests.yml/badge.svg)](https://github.com/dhomejaronat-design/ronat-kumar-dhomeja-projects/actions/workflows/tests.yml)

Software projects by Ronat Kumar Dhomeja, Computer Science student at the University of Northern British Columbia.

| Project | What it is | Stack |
|---|---|---|
| [Flash Sale Checkout](flash-sale-checkout) | A checkout API for limited product drops that never oversells: 500 shoppers racing for 100 units buy exactly 100 | Ruby, Rack, SQLite, Minitest, Python |
| [Impulse Physics Engine](impulse-physics) | A C++20 rigid-body physics engine with three broad phases, an impulse solver with friction, a multithreaded job system and deterministic results, simulating 16,000 spheres at 60 FPS | C++20, CMake, GoogleTest, raylib |
| [Payment Ledger](payment-ledger) | A payments API with idempotency keys so retries never charge twice, a double-entry ledger that always sums to zero, and a velocity fraud check | JavaScript, Node.js, node:test |
| [Online Cinema Ticket Booking System](online-cinema-ticket-booking-system) | A full stack cinema booking app with a live seat map, showtimes and an admin dashboard, plus a Java Spring Boot back end with double-booking protection | Angular, TypeScript, Node.js, Express, Java, Spring Boot, JPA, JUnit, MySQL |
| [Video Emotion Detection](emotion-detection) | A CNN trained from scratch that reads emotions and states like drowsiness from live video, at 64.73% test accuracy; ported to PyTorch and deployed with ONNX and OpenVINO (0.89 ms per face on CPU) | Python, TensorFlow, Keras, PyTorch, ONNX, OpenVINO, OpenCV |
| [Inventory Management System](inventory-management-system) | A full stack inventory app for products, categories and suppliers with a live dashboard, REST and GraphQL APIs | Angular, TypeScript, Node.js, Express, MySQL, Docker, AWS |
| [Ride Trips Data Pipeline](ride-trips-data-pipeline) | A daily batch pipeline that cleans 1M+ messy ride events with PySpark, gates them with data-quality checks, models a tested star schema with dbt, runs on Airflow, and analyzes a pricing A/B test | Python, PySpark, dbt, DuckDB, Airflow, pandas, SciPy |
| [LLM Inference Benchmarks](llm-inference-bench) | Load-tests vLLM one engine setting at a time (CUDA graphs, prefix caching, n-gram speculative decoding) for TTFT, TPOT and p95 latency, and adds a fused scale + causal mask + softmax kernel written in Triton; runs on a free Colab GPU | Python, vLLM, Triton, PyTorch, CUDA, asyncio, httpx, pytest |
| [CI/CD Failure Triage Bot](ci-cd-failure-triage-bot) | Reads failed test logs in a CI pipeline and explains the likely cause in plain English, plus a FastAPI service that answers questions from project docs | Python, FastAPI, LangChain, pytest, GitHub Actions, Docker |

Each project has its own README with how to run it and the design choices behind it. Every push runs all the tests automatically with GitHub Actions.
