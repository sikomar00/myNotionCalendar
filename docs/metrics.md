# 성능·안정성 측정 기록

PRD §3 성공 지표와 §6 PF·§9 S25 항목의 실측값. 기기는 Galaxy S25(SM-S931N, Android 17, 120Hz), 앱 데이터는 사용자 실제 📅 Calendar DB(약 90건).

## 측정 방법
| 지표 | 도구 | 명령 |
|---|---|---|
| 콜드 스타트 (PF-01) | Macrobenchmark `StartupBenchmark`, StartupTimingMetric, COLD 10회 | `sh ./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true -Pandroid.testInstrumentationRunnerArguments.class=com.ysdoing.notioncal.baselineprofile.StartupBenchmark` |
| Baseline Profile | `BaselineProfileGenerator` | `gradlew :app:generateBaselineProfile -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true` |
| 월 스와이프 프레임 (S25-05) | 앱 안 JankStats(`adb logcat -s NotionCalJank`) + Macrobenchmark `MonthSwipeBenchmark`(FrameTimingMetric) | 위와 같음 |
| 월 전환 조회 (PF-08) | `LargeDataQueryTest`(Robolectric, DB 2개 × 2,000건) | `gradlew :core:data:testDebugUnitTest` |
| 위젯 메모리 (PF-07·S25-02) | `dumpsys meminfo`, logcat IllegalArgumentException | — |
| 위젯 즉시 동작 → 다시 그림 (IX) | 액션 콜백 안 시간 로그(`즉시 동작 <이름> 반영: Xms`) | `adb logcat -d -s NotionCalWidget:D \| grep '즉시 동작'` |
| 오프라인 추가 E2E (PF-02) | adb 스크립트(맥) | `sh scripts/gate/offline_e2e.sh` (노션에 시험 일정 1건을 만들고 지우므로 돌리기 전 사용자 승인) |

- 측정 앱은 `benchmarkRelease`(release와 같은 ID `com.ysdoing.notioncal`, R8 적용, debug 키 서명)이다. 실제 토큰·DB를 등록해 두고 잰다.
- `leaveApksInstalledAfterRun=true`를 빼면 Gradle이 측정 뒤 앱을 지워 등록한 토큰도 사라진다.

## 결과 (2026-12-01, Baseline Profile 다시 만들기 — v2·Phase 14 코드 포함)

Profile 생성 여정(`Journeys.kt`)이 지금 화면과 어긋나 고쳤다. 예전 월 넘기기가 `By.scrollable`로 찾은 엉뚱한 목록을 밀어 '목록' 보기로 바뀐 채 다음 여정이 '월 그리드가 뜨지 않았습니다'로 멈췄다. 고친 점: 그리드가 3초 안에 안 보이면 '월' 보기 칩을 눌러 되돌림, 월 넘기기는 그리드 줄 높이에서 좌표로 밀기(20단계), 다시 그려진 칸을 잡아 생기는 `StaleObjectException`은 3번까지 다시 찾기.

| 컴파일 | timeToInitialDisplay | timeToFullDisplay | 앞 측정(10월 Profile) 대비 |
|---|---|---|---|
| Baseline Profile 없음 | 중앙값 147.9ms | 중앙값 386.7ms (374.7~417.8) | 비슷 |
| 새 Baseline Profile | 중앙값 145.3ms | **중앙값 250.5ms** (235.4~274.5) | −5ms(−2%), 최댓값 303.5 → 274.5ms |

- 규칙 31,742줄 → 32,989줄(v2 노션 보기·오늘 탭 등 새 코드가 들어감). Profile 효과 35%.
- 측정 동안 측정 앱 `RUN_ANY_IN_BACKGROUND`를 `ignore`, 끝난 뒤 `appops reset`.

## 위젯 즉시 동작 시간 로그 (IX, 2026-12-01 추가)

즉시 동작 7가지(보기 칸, 숫자 ±, 책 쪽 ±, 해빗 격자, 액션 버튼, 빠른 추가, 되돌리기)가 액션 수신부터 위젯 다시 그림 요청이 끝날 때까지를 `NotionCalWidget` 태그에 `즉시 동작 <이름> 반영: Xms`로 남긴다(`WidgetActionTiming.kt`). 데이터 변경 경로의 '위젯 갱신 완료' 로그(300ms 묶음 대기 포함)와 따로 잰다. 기기 실측은 **미검증**: 노션에 쓰는 동작이라 2주 실사용 중 로그를 모아 p95를 적는다.

## 결과 (2026-12-01, Phase 13 지표 재측정 — v2 노션 보기·Phase 14 화면 개편 뒤)

맥 + Galaxy S25(Android 17, 글꼴 0.8). 콜드 스타트는 10월과 같은 방법(측정 앱 `benchmarkRelease`에 사용자가 키를 넣고 📅 Calendar만 등록, Baseline Profile은 10월 것 그대로)이고, 나머지는 사용자가 쓰는 debug 앱(DB 6개: 일정·거래내역·예산·카테고리·습관 기록·습관, 노션 보기 1개)에서 쟀다. 노션 쓰기 지표는 사용자 승인을 받고 시험 일정 2개를 만든 뒤 휴지통으로 옮겼다.

### 콜드 스타트 — PF-01 ✅ (목표 1.0초)
| 컴파일 | timeToInitialDisplay | timeToFullDisplay (이번 달 일정 표시) | 10/16 대비 |
|---|---|---|---|
| Baseline Profile 없음 | 중앙값 144.7ms (136.6~164.4) | 중앙값 384.8ms (376.7~405.0) | +42ms |
| Baseline Profile 적용 | 중앙값 136.3ms (131.9~159.8) | **중앙값 255.6ms** (244.2~303.5) | +9ms (+4%) |

- 목표의 약 4분의 1 그대로다. Profile 효과는 34%다(10월 28%). Profile은 10월에 만든 것이라 v2·Phase 14 코드는 들어 있지 않았다(같은 날 다시 만듦, 위 절).
- 첫 시도에서 '측정 전에 이미 실행 중'으로 멈췄다(등록 직후 동기화가 프로세스를 깨움). 측정 동안만 측정 앱의 `RUN_ANY_IN_BACKGROUND`를 `ignore`로 두고 재측정, 끝난 뒤 `appops reset`으로 되돌렸다. Profile 적용 측정은 한 번 'Unable to confirm activity launch completion'(10월과 같은 일시 실패)으로 멈춰 그 테스트만 다시 돌렸다.
- 참고(debug 앱, `am start -W` 10회): 첫 화면 중앙값 약 250ms, `reportFullyDrawn` 중앙값 약 1.17초. R8·Profile이 없는 빌드라 지표 판단에 쓰지 않는다.

### PRD-v2 §2 지표
| 지표 | 목표 | 결과 |
|---|---|---|
| 데이터 변경 → 위젯 다시 그림 | 0.5초(p95) | 309~362ms(위젯 추가 직후 포함 10회, 300ms 묶음 대기 포함) ✅ |
| 위젯 '+'로 일정 추가 → 노션 생성(온라인) | 10초 | 저장 20:28:14.296 → 아웃박스 완료 20:28:15.107, **0.81초** ✅ |
| 앱에서 삭제 → 노션 휴지통 | 10초(되돌리기 창 포함) | 6.8초, 6.9초(삭제 되돌리기 대기 6초 포함) ✅ |
| 오프라인 추가 → 연결 후 반영 | 손실·중복 0 | 비행기 모드에서 추가 → 로컬 `local-` ID·아웃박스 1건 → 연결 3.7초 뒤 진짜 ID, 아웃박스 0 ✅(1건 확인, 50건 E2E는 미검증) |
| 전체 동기화 | 1,000개 60초 | DB 6개 1,868개 **17.0초**(앱 업데이트 직후 전체 조회, 33회 요청) ✅ |
| 월 넘김 프레임(S25-05) | 느린 프레임 5% 미만 | JankStats(debug) 40회 602프레임 중 1(0.2%) ✅ |
| 크래시·ANR | 0 | `dumpsys activity exit-info` 최근 기록에 CRASH·ANR 0 ✅(2주 실사용은 앞으로) |
| StrictMode(PF-03) | 0줄 | 0줄 ✅(삼성 FreecessController 서버 쪽 위반은 OEM 예외로 분류) |

- 미검증: 위젯 즉시 동작(칸 탭·±)에서 다시 그림까지. 등록한 Reading 보기는 갤러리라 ± 버튼이 없고 보기 칸 동작에는 시간 로그가 없었다(같은 날 추가, 위 절). 레시피로 위젯 완성(2분), 캐시에서 위젯 첫 그림(재부팅 필요), 보기 일치(진단 '노션과 비교'), 오프라인 50건. 오프라인 E2E 스크립트는 맥용으로 옮겼고(문법·라벨 대조까지) 기기 실행은 미검증.
- 관찰: 앱 업데이트(재설치) 뒤 첫 실행은 모든 DB를 전체 조회한다(`clearLastFullSync`, 설계). 개발 중 재설치가 잦으면 매번 15~17초 동기화가 돈다.

## 결과 (2026-10-16, 디자인 정체성·'달력 + 일정' 위젯 뒤 재측정)

10/14 이후 자체 글꼴(NotionCal Sans 1.05MB), 앱 테마, 강조 일정, '달력 + 일정' 위젯, `:core:designsystem` 모듈이 들어와 Baseline Profile을 다시 만들고 쟀다. 조건은 10/14와 같다(실제 📅 Calendar DB, 측정 앱에 사용자가 토큰 입력). 측정 앱은 배터리 최적화 안내 배너가 뜬 상태였다.

### 콜드 스타트 — PF-01 ✅
| 컴파일 | timeToInitialDisplay | timeToFullDisplay (이번 달 일정 표시) | 10/14 대비 |
|---|---|---|---|
| Baseline Profile 없음 | 중앙값 161.3ms (145.8~227.5) | 중앙값 342.3ms (315.9~429.5) | +24ms |
| Baseline Profile 적용 | 중앙값 146.1ms (138.6~159.2) | **중앙값 246.8ms** (214.0~261.8) | +15ms (+6%) |

- 목표 1.0초의 약 4분의 1이다. 늘어난 15ms는 글꼴·테마·화면 코드 증가 때문으로 추정하며, 트레이스로 나눠 보지는 않았다. Profile 적용 효과는 28%로 그대로다.
- Profile 규칙 27,444 → 31,742줄, 앱 클래스 줄 1,551 → 2,486줄.
- 첫 실행에서 콜드 스타트 두 테스트가 7·10회째에 "앱이 이미 실행 중", "실행 완료 확인 불가"로 멈췄다. 앱의 백그라운드 동기화 작업이 측정 사이 프로세스를 깨운 것으로 보고 다시 돌려 10회 모두 통과했다.

### 월 스와이프 프레임 — S25-05 ✅
| 기준 | 프레임 | 느린 프레임 | 10/14 |
|---|---|---|---|
| JankStats(앱 안), 스와이프 44회 | 1,016 | **1 (0.1%)** | 0.0% |
| FrameTimingMetric `frameOverrunMs > 8.3ms`, 5회 × 6스와이프 | 727 | 12 (1.7%) | 1.6% |
| 참고: `frameOverrunMs > 0` | 727 | 62 (8.5%) | 17.7% |

- frameDurationCpuMs P50 4.5ms, P90 6.2ms, P99 18.1ms(10/14: 5.3·7.4·17.7ms).
- 마감을 조금 넘기는 프레임이 17.7%에서 8.5%로 줄었다(원인은 따로 분석하지 않았다). 한 프레임 이상 밀림은 1.6%에서 1.7%로 비슷하다.

## 결과 (2026-10-14, 게이트 4)

### 콜드 스타트 — PF-01, §3 목표 1.0초 이하 ✅
| 컴파일 | timeToInitialDisplay (첫 프레임) | timeToFullDisplay (이번 달 일정 표시) |
|---|---|---|
| Baseline Profile 없음 | 중앙값 142.7ms (134.5~153.0) | 중앙값 318.3ms (302.0~353.9) |
| Baseline Profile 적용 | 중앙값 137.8ms (124.0~148.1) | **중앙값 232.2ms** (218.7~241.3) |

- 목표 판단은 timeToFullDisplay(월 화면에 이번 달 일정을 그린 시점, `ReportDrawnWhen`)로 한다. Profile 적용으로 27% 줄었다.
- Profile: `app/src/release/generated/baselineProfiles/` (규칙 27,444줄, 앱 클래스 1,551줄).

### 월 스와이프 프레임 — S25-05, §3 목표 느린 프레임 5% 미만 ✅
| 기준 | 프레임 | 느린 프레임 |
|---|---|---|
| JankStats(앱 안, 기본 판정: 프레임 시간이 정상의 2배 초과), 스와이프 12회 | 456 | **0 (0.0%)** |
| FrameTimingMetric `frameOverrunMs > 8.3ms`(120Hz에서 한 프레임 이상 밀림), 5회 × 6스와이프 | 853 | 14 (1.6%) |
| 참고: `frameOverrunMs > 0`(마감을 조금이라도 넘김) | 853 | 151 (17.7%) |

- frameDurationCpuMs P50 5.3ms, P90 7.4ms, P99 17.7ms.
- 마감을 1ms 안팎으로 넘기는 프레임이 17.7% 있다. 눈에 띄는 끊김(한 프레임 이상 밀림)은 1.6%다. 개선 여지로 남긴다(그리드 재구성 비용).

### 그 밖
| 항목 | 결과 |
|---|---|
| PF-08 월 전환 조회(4,000건) | 중앙값 20.9ms, 최대 37.2ms (PC Robolectric, 목표 100ms) ✅ |
| 위젯 반영(WG-05, §3 0.5초) | 요청 → 갱신 완료 307~435ms(300ms 묶음 대기 포함) ✅ |
| 퀵 시트 표시(WI-01) | 26~51ms |
| 앱 메모리(debug 빌드, 월 화면) | TOTAL PSS 124MB, Graphics 5MB |
| 위젯 비트맵(PF-07·S25-02) | 위젯 소스에 비트맵 API 0(`WidgetNoBitmapTest`), 글꼴·화면 확대 9개 조합 동안 IllegalArgumentException 0 ✅ |
| StrictMode(PF-03) | 위반 0 ✅ |

### S25-06 글꼴 × 화면 확대 조합
글꼴 0.8·1.0·2.0 × 밀도 420(사용자 설정)·480(기본)·540(확대). 스크린샷: `docs/shots/s25-06/`.
- 검증 중 고친 것:
  - 위젯이 기기 글꼴 변경을 모르고 예전 배율로 줄 높이를 계산하던 문제를 고쳤다.
  - 줄 높이 비율을 실측값(1.65배)으로 바꿨다.
  - 위젯 글자가 기기 글꼴을 1.3배까지만 따르게 했다.
- 9개 조합 모두 잘림이 없다. 칸에 다 들어가지 않는 일정은 "+N"으로 줄인다.
- 미검증: 홈 화면 격자 설정 변경, 위젯 크기 최소~최대 조합(손 조작 필요).

### S25-09 메모리 한도 종료
- 이 기기는 `am memory-limiter status`가 `disabled`라 수동 한도(`manual <PID> 1`)도 적용되지 않았다.
- 메모리 한도로 종료되는 상황은 미검증이다. 진단 화면의 종료 사유 표시는 실제 기록(강제 종료, 앱 업데이트, 메모리 부족 등)으로 확인했다.
