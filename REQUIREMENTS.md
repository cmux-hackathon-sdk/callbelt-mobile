# [KOR] Project Sentinel: 안드로이드 앱 요구사항 명세서

## 1. 프로젝트 개요
* **목표:** 보이스피싱 의심 통화 시 AI가 개입하여 사용자를 보호하고 증거를 채취하는 안드로이드 네이티브 앱.
* **핵심 가치:** 프라이버시 보호(On-device), 실시간 지능 대응, 수사 증거 자동화.

## 2. 기술 스택
* **언어/UI:** Kotlin, Jetpack Compose
* **비동기 처리:** Coroutines & Flow
* **네트워킹:** Retrofit2, Ktor (WebSocket)
* **백엔드 연동:** Supabase (DB/Real-time)

## 3. 상세 요구사항

### R1. 통화 감지 및 상태 관리 (Call Monitoring)
* 전화 수신(RINGING), 통화 중(OFFHOOK), 통화 종료(IDLE) 상태를 실시간으로 모니터링해야 함.
* `Foreground Service`를 통해 앱이 백그라운드에 있을 때도 감지 기능이 유지되어야 함.

### R2. 스마트 오버레이 UI (Shield Overlay)
* 통화 수신 시 기본 전화 앱 위에 Sentinel UI(분석창)를 노출해야 함 (`System Alert Window`).
* 실시간 분석 자막, 위험도 게이지(0~100%), AI 핸드오프 버튼을 포함해야 함.

### R3. AI 핸드오프 및 대응 (Decoy Handoff)
* 사용자 승인 시 Gemini Live 에이전트가 통화 주도권을 가져와 대응을 시작함.
* 사기꾼의 답변으로부터 기관명, 계좌번호, 사건번호 등의 엔티티를 실시간 추출해야 함.

### R4. 결과 리포트 및 인텔리전스 (Forensics)
* 통화 종료 후 즉시 분석 요약 리포트를 생성하고 Supabase로 전송해야 함.
* 추출된 정보를 바탕으로 경찰 신고용 PDF 또는 텍스트 리포트 생성 기능을 제공해야 함.

---

# [ENG] Project Sentinel: Android App Requirements Specification

## 1. Project Overview
* **Goal:** A native Android app that uses AI to intervene in suspicious calls, protect users, and gather forensic evidence.
* **Core Values:** Privacy-first (On-device), Real-time Intelligence, Automated Evidence.

## 2. Tech Stack
* **Language/UI:** Kotlin, Jetpack Compose
* **Asynchrony:** Coroutines & Flow
* **Networking:** Retrofit2, Ktor (WebSocket)
* **Backend:** Supabase (DB/Real-time)

## 3. Detailed Requirements

### R1. Call Detection & State Management
* Monitor call states (RINGING, OFFHOOK, IDLE) in real-time.
* Maintain detection persistence using a `Foreground Service` even when the app is in the background.

### R2. Smart Overlay UI (Shield Overlay)
* Display the Sentinel UI over the native dialer during an incoming call (`System Alert Window`).
* Include real-time transcripts, a risk gauge (0~100%), and an AI Handoff button.

### R3. AI Handoff & Response (Decoy Agent)
* Upon user consent, the Gemini Live agent takes over the conversation.
* Extract key entities (Organization, Account Number, Case ID) from the scammer's responses in real-time.

### R4. Post-Call Analysis & Forensics
* Generate an immediate summary report after the call ends and sync it with Supabase.
* Provide a feature to generate police-ready incident reports (PDF/Text) based on extracted evidence.
