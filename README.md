# 깨움 (MyAlarm) — 알람 앱 + 서버 통합 프로젝트

```
MyProject/
├─ app/      안드로이드 앱 (Kotlin + Jetpack Compose). Android Studio 에서 이 폴더 전체를 열면 됩니다.
│  ├─ AlarmScheduler / AlarmReceiver / AlarmSoundService   … 알람 예약·울림 (기존 백엔드 로직)
│  ├─ AlarmRingActivity                                    … 알람이 울릴 때 뜨는 문제 풀이 화면
│  └─ ui/                                                  … 웹 "깨움" 디자인을 Compose 로 옮긴 화면
└─ server/   Next.js + Payload CMS (공유 문제를 저장하는 서버). 앱 빌드에는 필요 없습니다.
```

## 처음 실행할 때
1. Android Studio 로 `MyProject` 를 열고 Gradle Sync.
2. 에뮬레이터/실기기에서 실행 → 알림 권한 허용.
3. 앱의 `설정 > 알람 권한 점검` 에서 세 항목이 모두 "허용됨"인지 확인.

## 서버(공유 문제) 연결 — 선택
`app/src/main/java/com/example/myalarm/SharedProblemsRepository.kt` 의 `AppConfig.SERVER_URL` 에
`server/` 를 배포한 주소(https)를 적으면 알림창에 공유된 문제가 나옵니다. 비워두면 서버 없이 동작합니다.

## 사진으로 문제 등록 (OCR → DB)

- `ocr/` : ML Kit 글자 인식(영문 + 한글 해설) → `QuestionParser` 가 문제/보기(A·B·C)/해설 분리
- `data/` : Room DB (`Question`, `QuestionDao`, `AppDatabase`)
- 화면: 홈의 카메라 버튼(ScannerSheet) → 사진 찍기/앨범 선택 → 자동 저장.
  저장된 문제는 "문제" 탭과 설정의 "저장된 문제 모아보기"에서 정답 선택·삭제 가능.
- 포함하지 않은 것: Firebase 동기화, TTS 듣기 퀴즈 (패키지명이 달라 빌드가 깨져서 제외)
