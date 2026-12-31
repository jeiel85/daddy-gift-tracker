# 경조사 인맥 관리

![경조사 인맥 관리](docs/assets/feature.png)

누구에게 얼마를 보내고 받았는지 적는 안드로이드 장부입니다. 기록은 휴대폰 안에만 저장되고, 앱에는 인터넷 권한이 없습니다.

## 기능

- **장부**: 보낸 돈과 받은 돈, 화환·선물, 날짜(모르면 비워 둠), 장소, 메모. 초성으로 찾기, 달별 묶음, 지운 뒤 되돌리기
- **금액 참고**: 그 사람에게 전에 받은 금액과, 같은 관계·같은 경조사에 내가 보내 온 금액의 가운데 값. 모두 내 장부에서 나온 값입니다
- **내 행사**: 들어온 봉투를 이름과 금액만으로 이어서 적기, 인사 여부, 명단 내보내기
- **다가오는 일**: 청첩장·부고 글에서 날짜·시각·장소 읽기(붙여넣기, 공유), 전날 저녁·당일 아침·생일 알림
- **봉투 쓰기**: 경조사별로 봉투 앞뒤에 쓰는 말
- **백업**: 고른 파일에 자동 백업(쓰고 나서 다시 읽어 확인), 되살리기와 되돌리기
- **표**: 엑셀(.xlsx)·CSV(UTF-8, CP949) 가져오기, CSV 내보내기
- **앱 잠금**: 휴대폰의 지문·얼굴·비밀번호

## 구조

MVVM 한 모듈입니다. 화면은 상태를 받아 그리고, 바꾸는 일은 `LedgerActions`로만 부탁합니다.

| 패키지 | 맡은 일 |
| --- | --- |
| `domain` | 화면과 저장소를 모르는 규칙. 날짜·금액 읽기, 이름 찾기, 금액 참고, 초대 글 해석, 표·백업 형식 |
| `data` | Room 표와 마이그레이션, `LedgerRepository`(여러 표를 함께 바꾸는 일은 모두 트랜잭션), 설정, 파일 읽고 쓰기 |
| `notification` | 장부에서 울릴 알람을 계산해 맞추고, 울릴 때 장부를 다시 읽어 글을 만듦 |
| `viewmodel` | 장부를 화면용 `Book`으로 정리, 저장·되돌리기·백업 흐름 |
| `ui` | `theme`(색·글꼴), `components`(입력칸·봉투·줄), `screens`(화면) |

지킬 것

- 데이터베이스를 바꾸면 버전을 올리고 마이그레이션과 `MigrationTest`를 함께 고칩니다. `app/schemas/`에 표 구조가 남습니다. 장부를 비우고 새로 만드는 방식(`fallbackToDestructiveMigration`)은 쓰지 않습니다.
- 사람을 넣을 때 `REPLACE`를 쓰지 않습니다. 외래 키 때문에 그 사람의 기록이 함께 지워집니다.
- 색은 돈의 방향에만 씁니다. 보냄은 주홍, 받음은 쪽빛이고, 옆에 글로도 적습니다.

## 빌드와 확인

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

JDK 21이 필요합니다. 시험은 모든 화면을 `app/build/screens/`에 그림으로 남기며, CI에서는 `screens` 산출물로 받습니다.

- Application ID: `com.jeiel.daddygifttracker`
- 버전: 2.0.0 (`versionCode` 3), minSdk 24, targetSdk 36
- 릴리스 서명 파일은 `.keystore/`에만 두고 Git에 넣지 않습니다.

## 글꼴과 그림

- Pretendard, 본명조(Noto Serif KR): SIL Open Font License 1.1. 필요한 글자만 추려 이름을 바꿔 넣었고, 전문은 `app/src/main/assets/licenses/`에 있습니다.
- 아이콘 원본: `art/icon-1024.png`
