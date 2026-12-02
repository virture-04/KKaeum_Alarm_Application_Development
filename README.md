# 깨움 — 영어 문제를 풀어야 꺼지는 알람 앱

알람이 울리면 영어 듣기 문제(TOEIC Part 2 형식)를 풀어야 알람이 꺼지는 안드로이드 앱입니다.
교재를 사진으로 찍어 문제를 등록하고, 다른 사람과 문제를 공유할 수도 있습니다.

## 주요 기능

### 알람
- 알람 추가·수정·삭제, 반복 요일, 볼륨, 난이도(풀어야 할 문제 수) 설정
- 앱 디자인에 맞춘 바퀴형 시간 선택창
- 휴대폰을 재부팅해도 알람이 다시 예약됨
- 앱이 백그라운드에 있으면 소리 나는 알림 하나로 알려 주고, 앱을 보고 있으면 바로 문제 화면이 열림

### 알람 끄기: 듣기 문제
1. 알람이 울리면 "밀어서 문제 듣기"를 밀고 3·2·1 카운트다운
2. 문제와 보기 A/B/C를 TTS가 읽어 줌 (문제 글자는 보이지 않음)
3. 읽기가 끝나면 5초 안에 보기를 고르고, 마지막으로 고른 답으로 채점
4. 틀리면 맞힌 개수에 들어가지 않고, 이미 나온 문제를 뺀 다른 문제로 넘어감
5. 정해진 개수만큼 맞히면 알람이 꺼짐

### 문제 모으기
- **사진으로 등록 (OCR)**: 카메라 버튼으로 교재를 찍거나 앨범에서 고르면 ML Kit가 글자를 읽고, 문제·보기·정답·해설을 나눠 저장
- **공유 문제 가져오기**: 다른 사람이 올린 문제를 "내 문제로 저장" (문제 탭에서 최신 2개, "더 보기"에서 전체)
- **서버에 올리기**: 정답과 해설까지 있는 내 문제를 골라 한 번에 공유
- 알람과 연습에는 사진으로 등록한 문제와 공유에서 가져온 문제를 모두 사용

### 연습과 기록
- 문제 탭 맨 위의 "랜덤 문제 한 판"으로 저장한 문제 중 하나를 바로 풀어 보기
- 최근에 풀었던 문제, 틀렸던 문제 모아보기
- 기록 탭: 한 번에 알람을 끈 날 달력, 연속 성공, 성공률, 오답률

### 그 밖에
- 설정: 알람 권한 점검, 알람 그룹, 저장된 문제 모아보기
- 앱을 열 때 아이콘 애니메이션 (안드로이드 12 이상)

## 처음 실행할 때
1. Android Studio로 이 폴더를 열고 Gradle Sync
2. 에뮬레이터나 실제 기기에서 실행하고 알림 권한 허용
3. 앱의 `설정 > 알람 권한 점검`에서 모든 항목이 "허용됨"인지 확인

- 최소 안드로이드 8.0 (API 26)
- 이전 버전이 설치된 기기에서 아이콘이 예전 그대로 보이면 앱을 지우고 다시 설치하세요.

## 폴더 구조

```
app/src/main/java/com/example/myalarm/
├─ AlarmScheduler / AlarmReceiver / BootReceiver   알람 저장·예약 (AlarmManager.setAlarmClock)
├─ AlarmSoundService / AlarmRing                   알람 소리와 알림 (알림은 하나로 합쳐 사용)
├─ MainActivity                                    메인 화면, 스플래시 애니메이션
├─ Problems / AppStore                             문제 출제, 풀이 기록·성공한 날 저장
├─ SharedProblemsRepository                        공유 문제 (Firebase Firestore, 익명 로그인)
├─ ocr/                                            ML Kit 글자 인식 + QuestionParser (문제·해설 분리)
├─ data/                                           Room DB (사진으로 등록하거나 가져온 문제)
└─ ui/                                             Jetpack Compose 화면
   ├─ AlarmRingOverlay, QuestionSpeaker            알람 듣기 문제 화면, TTS
   ├─ AlarmsTab, ProblemsTab, HistoryTab, SettingsTab
   └─ TimePicker, Overlays …
server/                                            예전 서버(Next.js + Payload CMS). 지금 앱은 사용하지 않음
```

## 공유 문제 서버 (Firebase)
- Firestore의 `questions` 컬렉션에 공유 문제를 저장합니다. SDK 없이 REST API로 통신합니다.
- 프로젝트 ID와 API 키는 `SharedProblemsRepository.kt`의 `AppConfig`에 있습니다.
- 앱은 Firebase 익명 로그인으로 읽고 씁니다. Firestore 보안 규칙에서 로그인한 사용자의 읽기·쓰기를 허용해야 합니다.
