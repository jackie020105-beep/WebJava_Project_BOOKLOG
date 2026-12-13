# BOOKLOG - 개인 독서 기록 웹서비스

내 서재에 책을 담고 회독별 독서 상태와 날짜를 기록하는 웹서비스입니다. 회원가입·로그인, 내 정보 조회·수정·탈퇴, 서재 검색·필터, 회독 관리, YES24 도서 검색과 공개 상세, 도서 등록 요청 및 처리 상태 조회, 회독별 독후감, 공개 리뷰·별점, 글귀 작성과 좋아요·저장·순위 조회를 지원합니다. 공개 게시글 신고와 관리자 조치, 날짜별 추천 글귀도 제공합니다. 날짜별·최종 공개 독후감을 모아 보고 월별 선정작을 확인할 수도 있습니다.

## 개발 환경과 로컬 실행

- Eclipse, JDK 21, Apache Tomcat 11, Dynamic Web Module 6.1
- Java Servlet, JSP, JDBC, Oracle Database Free 26ai, Gson 2.13.2

1. [Oracle 데이터베이스 준비](#oracle-데이터베이스-준비)를 완료합니다.
2. 저장소를 클론한 뒤 Eclipse에서 **File → Import → General → Existing Projects into Workspace**로 `BOOKLOG`를 가져옵니다.
3. Eclipse의 **Window → Preferences → Server → Runtime Environments**에서 **Apache Tomcat v11.0**을 등록하고 설치 경로와 JDK 21을 지정합니다.
4. [Oracle JDBC 다운로드](https://www.oracle.com/database/technologies/appdev/jdbc-downloads.html)에서 준비한 `ojdbc17.jar`를 `src/main/webapp/WEB-INF/lib/`에 넣습니다. 폴더가 없으면 만듭니다. 드라이버는 로컬 실행 환경에서 준비합니다.
5. Eclipse의 **Servers** 뷰에 Tomcat이 없으면 빈 곳을 우클릭해 **New → Server**에서 **Tomcat v11.0 Server**를 만들고 `BOOKLOG`를 추가합니다. [Eclipse 서버 생성 안내](https://help.eclipse.org/latest/topic/org.eclipse.wst.server.ui.doc.user/topics/twcrtins.html)
6. **Servers**에서 Tomcat을 더블클릭하고 **Open launch configuration → Environment**에 `BOOKLOG_DB_PASSWORD`와 `BOOKLOG_YES24_API_KEY`를 추가합니다. 각각 Oracle `BOOKLOG` 계정 비밀번호와 YES24 API 키를 입력하고 Tomcat을 재시작합니다.
7. `src/main/webapp/index.jsp`를 우클릭하고 **Run As → Run on Server**로 실행합니다.

YES24 응답 파싱에 쓰는 Gson은 `src/main/webapp/WEB-INF/lib/`에 포함되어 있습니다. 등록 요청 표지는 Tomcat을 실행하는 계정의 사용자 폴더 아래 `.booklog/covers/`에 저장됩니다. 공통 도서나 등록 요청에서 사용 중인 표지 파일은 유지됩니다. 연결이 끊긴 표지는 정리 대기에 등록하며 Tomcat이 파일 삭제를 재시도합니다.

| 화면 | 주소 | 접속 조건 |
| --- | --- | --- |
| BOOKLOG 첫 화면 | [http://localhost:8080/BOOKLOG/index.jsp](http://localhost:8080/BOOKLOG/index.jsp) | Tomcat 실행 |
| 로그인 | [http://localhost:8080/BOOKLOG/login.do](http://localhost:8080/BOOKLOG/login.do) | 로그인 전 |
| 회원가입 | [http://localhost:8080/BOOKLOG/signup.do](http://localhost:8080/BOOKLOG/signup.do) | 로그인 전 |
| 내 서재 | [http://localhost:8080/BOOKLOG/myLibrary.do](http://localhost:8080/BOOKLOG/myLibrary.do) | 일반 회원 로그인 |
| 내 서재 도서 상세 | `http://localhost:8080/BOOKLOG/myLibraryDetail.do?shelfId={서재도서번호}` | 내 서재에서 도서 제목을 선택하면 번호가 자동으로 들어감 |
| 도서 찾기 | [http://localhost:8080/BOOKLOG/bookSearch.do](http://localhost:8080/BOOKLOG/bookSearch.do) | 일반 회원 로그인 |
| YES24 도서 상세 | `http://localhost:8080/BOOKLOG/publicBook.do?itemId={YES24상품번호}` | 검색 결과에서 공개 도서를 선택하면 번호가 자동으로 들어감 |
| 관리자 등록 도서 상세 | `http://localhost:8080/BOOKLOG/registeredBook.do?bookId={공통도서번호}` | 승인된 도서 또는 내 서재 상세의 공개 도서 보기에서 이동 |
| 없는 책 등록 요청 | [http://localhost:8080/BOOKLOG/bookRequest.do](http://localhost:8080/BOOKLOG/bookRequest.do) | 일반 회원 로그인 |
| 내 도서 등록 요청 | [http://localhost:8080/BOOKLOG/myBookRequests.do](http://localhost:8080/BOOKLOG/myBookRequests.do) | 일반 회원 로그인 · 본인 요청 조회 |
| 글귀 | [http://localhost:8080/BOOKLOG/quotes.do](http://localhost:8080/BOOKLOG/quotes.do) | 일반 회원 로그인 · 전체 글귀와 내가 쓴 글귀 |
| 저장한 글귀 | [http://localhost:8080/BOOKLOG/savedQuotes.do](http://localhost:8080/BOOKLOG/savedQuotes.do) | 일반 회원 로그인 · 본인 저장 목록 |
| 글귀 순위 | [http://localhost:8080/BOOKLOG/quoteRanking.do](http://localhost:8080/BOOKLOG/quoteRanking.do) | 일반 회원 로그인 · 오늘 조회수·좋아요, 최근 1시간 급상승 |
| 추천 글귀 | [http://localhost:8080/BOOKLOG/featuredQuotes.do](http://localhost:8080/BOOKLOG/featuredQuotes.do) | 일반 회원 로그인 · 날짜별 추천과 선정 이유 |
| 공개 독후감 전체 보기 | [http://localhost:8080/BOOKLOG/publicReadingNotes.do](http://localhost:8080/BOOKLOG/publicReadingNotes.do) | 일반 회원 로그인 · 독후감 정렬, 월별 선정작 조회 |
| 내 정보 | [http://localhost:8080/BOOKLOG/myProfile.do](http://localhost:8080/BOOKLOG/myProfile.do) | 일반 회원 로그인 |
| 내 정보 수정 | [http://localhost:8080/BOOKLOG/myProfileEdit.do](http://localhost:8080/BOOKLOG/myProfileEdit.do) | 일반 회원 로그인 |
| 일반 회원 탈퇴 확인 | [http://localhost:8080/BOOKLOG/withdrawal.do](http://localhost:8080/BOOKLOG/withdrawal.do) | 일반 회원 로그인 후 내 정보에서 진입 |
| 정지 회원 탈퇴 본인 확인 | [http://localhost:8080/BOOKLOG/suspendedWithdrawal.do](http://localhost:8080/BOOKLOG/suspendedWithdrawal.do) | 정지 회원 계정으로 본인 확인 |
| 관리자 회원 관리 | [http://localhost:8080/BOOKLOG/adminMembers.do](http://localhost:8080/BOOKLOG/adminMembers.do) | 관리자 로그인 · 회원 검색·정지·해제·탈퇴 |
| 관리자 도서 등록 요청 | [http://localhost:8080/BOOKLOG/adminBookRequests.do](http://localhost:8080/BOOKLOG/adminBookRequests.do) | 관리자 로그인 · 요청 승인·반려 |
| 관리자 공통 도서 관리 | [http://localhost:8080/BOOKLOG/adminBooks.do](http://localhost:8080/BOOKLOG/adminBooks.do) | 관리자 로그인 · 관리자 등록 도서 정보·표지 수정 |
| 관리자 신고 처리 | [http://localhost:8080/BOOKLOG/adminReports.do](http://localhost:8080/BOOKLOG/adminReports.do) | 관리자 로그인 · 신고 확인, 경고, 게시글 숨김·복구 |
| 관리자 신고·조치 이력 | [http://localhost:8080/BOOKLOG/adminModerationHistory.do](http://localhost:8080/BOOKLOG/adminModerationHistory.do) | 별도 이력 열람 권한이 있는 관리자 |
| 관리자 추천 글귀 관리 | [http://localhost:8080/BOOKLOG/adminFeaturedQuotes.do](http://localhost:8080/BOOKLOG/adminFeaturedQuotes.do) | 관리자 로그인 · 한국시간 기준 날짜별 선정·해제 |
| 관리자 월별 독후감 선정 | [http://localhost:8080/BOOKLOG/adminMonthlyReading.do](http://localhost:8080/BOOKLOG/adminMonthlyReading.do) | 관리자 로그인 · 전월 독후감 검토·선정·발표 |

### 로컬 동작 확인

1. 회원가입에서 아이디 중복 확인을 하고, 가입한 일반 회원으로 로그인해 내 서재와 내 정보를 엽니다.
2. 내 서재에 담을 공통 도서가 없다면 [서재 테스트용 도서](#3-서재-테스트용-도서-넣기-선택)를 먼저 추가합니다. 도서를 담은 뒤 상세 화면에서 1회독을 확인합니다.
3. 도서 상세에서 **읽기 시작 → 중지 → 다시 읽기 시작 → 완독**을 누릅니다. 같은 회독에 독서 구간이 두 개 남고 날짜가 자동 기록되는지 확인합니다. 완독 후에는 **새 회독 시작**으로 다음 회독을 만들 수 있습니다.
4. 로그인 유지를 선택하고 브라우저를 다시 열었을 때 인증이 복원되는지 확인합니다. 로그아웃 후 내 서재에 접근하면 다시 로그인해야 합니다.
5. 별도 테스트 계정으로 도서를 담고 독서 구간을 기록한 뒤 탈퇴합니다. 해당 계정의 서재·회독·독서 구간은 삭제되고 공통 도서는 유지됩니다.
6. 도서 찾기에서 YES24 검색 결과와 공개 상세를 연 뒤 서재에 담습니다. 같은 책을 다시 담아도 서재 항목과 회독이 늘지 않는지 확인합니다.
7. 없는 책 등록 요청에 JPG 또는 PNG 표지 한 장을 첨부하고, 내 도서 등록 요청에 대기 상태와 첨부 링크가 표시되는지 확인합니다. 표지 첨부는 선택이며 최대 5MB입니다.
8. 내 서재의 도서 상세에서 날짜별 독후감을 작성합니다. **완독**을 누른 뒤 최종 독후감 화면에서 해당 회독의 날짜별 글을 확인합니다. 첫 완독 후 공개 리뷰를 작성·수정할 수 있습니다. 별점은 완독 전에도 저장할 수 있습니다.
9. 내 서재 상세에서 글귀를 작성한 뒤 공개 도서 상세와 글귀 목록에서 확인합니다. 다른 일반 회원으로 좋아요와 저장을 각각 눌러 상태가 독립적으로 유지되는지 확인합니다. 순위는 한국시간 기준 10분마다 갱신됩니다.
10. 관리자 계정으로 회원 목록과 도서 등록 요청을 엽니다. 별도 일반 회원 계정의 정지·해제를 확인한 뒤, 테스트용 등록 요청을 승인하거나 반려해 회원 화면에 결과가 표시되는지 확인합니다. 승인하면 요청자 서재에 책과 1회독이 생성됩니다.
11. 일반 회원으로 다른 회원의 공개 리뷰·독후감·글귀를 신고합니다. 관리자로 접수 내역과 처리 결과, 경고·숨김·복구를 확인합니다. 별도 권한을 부여한 관리자는 신고·조치 이력도 확인할 수 있습니다.
12. 관리자 추천 글귀 관리에서 날짜를 지정해 공개 글귀를 선정합니다. 회원 화면에서 해당 날짜와 선정 이유를 확인한 뒤, 해제한 글귀나 숨김·삭제된 글귀가 공개 추천에서 빠지는지 확인합니다.
13. 일반 회원으로 공개 독후감 목록에서 최신순·조회수순·좋아요순을 바꿔 봅니다. 상세에 들어갈 때 조회수가 증가하고, 좋아요 추가·취소가 목록에 반영되는지 확인합니다.
14. 관리자 화면에서 한국시간 기준 1~4일에 전월 공개 독후감 한 편을 선정하고, 5일에 발표합니다. 일반 회원 화면에는 발표된 공개 글과 선정 이유가 표시됩니다.

## Oracle 데이터베이스 준비

| 접속 항목 | 값 |
| --- | --- |
| 호스트 | `localhost` |
| 포트 | `1521` |
| 서비스 이름 | `FREEPDB1` |
| 애플리케이션 계정 | `BOOKLOG` |
| JDBC URL | `jdbc:oracle:thin:@//localhost:1521/FREEPDB1` |

SQL Developer에서 각 파일을 열고 해당 접속을 선택한 뒤 **F5(스크립트 실행)**로 실행합니다.

### 1. 새 DB에서 BOOKLOG 계정 만들기

이미 `BOOKLOG`로 접속할 수 있으면 2단계부터 실행합니다. 신규 설치에서는 관리 권한이 있는 계정으로 `FREEPDB1`에 접속합니다. [01-create-user.sql](db/oracle/01-create-user.sql)의 `<로컬_DB_비밀번호>`를 로컬에서 정한 비밀번호로 바꾼 뒤 실행합니다. 실제 비밀번호는 Tomcat의 `BOOKLOG_DB_PASSWORD` 실행 설정에 입력합니다.

### 2. 회원·인증·서재 테이블 설치 또는 갱신

`BOOKLOG` 계정으로 접속해 [02-schema.sql](db/oracle/02-schema.sql)을 실행합니다. 새 DB에는 회원·인증·서재 테이블 5개가 생성됩니다. 기존 DB에서는 `T_SHELF.LAST_EDITED_AT`이 없을 때 추가됩니다. 스크립트 끝의 조회 결과에서 테이블 5개와 `UX_T_ROUND_ONE_INCOMPLETE` 고유 인덱스를 확인합니다.

### 3. 서재 테스트용 도서 넣기 (선택)

서재에 담을 공통 도서가 필요하면 `BOOKLOG` 계정으로 [03-seed-test-data.sql](db/oracle/03-seed-test-data.sql)을 실행합니다.

### 4. 도서 검색·등록 요청 스키마 설치 또는 갱신

2단계 실행 후 `BOOKLOG` 계정으로 [04-book-search-request.sql](db/oracle/04-book-search-request.sql)을 실행합니다. 이 스크립트는 도서 등록 요청과 검토, 로컬 표지 파일, 파일 정리 대상 테이블을 구성하고 `T_BOOK`의 표지 외래 키와 도서 출처 제약을 적용합니다. 3단계의 테스트 도서는 선택입니다.

### 5. 독후감·리뷰·별점 테이블 준비

2단계 적용을 마친 뒤 `BOOKLOG` 계정에서 [05-reviews-ratings.sql](db/oracle/05-reviews-ratings.sql)을 스크립트로 실행합니다. 설치 결과에서 `T_POST`와 `T_RATING`을 확인합니다.

### 6. 글귀 반응 테이블 준비

5단계 적용 후 `BOOKLOG` 계정으로 [06-quotes-reactions.sql](db/oracle/06-quotes-reactions.sql)을 실행합니다. 글귀 본문은 기존 `T_POST`에 저장합니다. 설치 결과에서 좋아요(`T_POST_LIKE`), 좋아요 순위 집계 이력(`T_QUOTE_LIKE_INTERVAL`), 개인 저장(`T_QUOTE_SAVE`), 클릭 조회(`T_POST_VIEW`) 테이블을 확인합니다.

### 7. 관리자 회원·도서 관리 준비

6단계 적용 후 `BOOKLOG` 계정으로 [07-admin-members-books.sql](db/oracle/07-admin-members-books.sql)을 실행합니다. 회원 상태 변경과 관리자 탈퇴 처리 이력을 `T_MOD_ACTION`에 기록합니다. 도서 검토와 표지 정리는 4단계에서 설치한 테이블을 사용합니다.

### 8. 신고 처리·추천 글귀 준비

7단계 적용 후 `BOOKLOG` 계정으로 [08-reports-featured-quotes.sql](db/oracle/08-reports-featured-quotes.sql)을 실행합니다. `T_REPORT`, `T_REPORT_PARTY`, `T_ADMIN_HISTORY_ACCESS`, `T_FEATURE`를 설치하고 신고와 기존 조치 이력을 연결합니다.

**선택 사항** · 이력 열람 권한을 부여할 관리자가 있으면 8단계 적용 후 [grant-admin-history-access.sql](db/oracle/grant-admin-history-access.sql)의 `관리자_아이디`를 해당 계정의 로그인 아이디로 바꾸고, `BOOKLOG` 계정으로 실행합니다.

탈퇴한 당사자의 신고·조치 이력은 11단계에서 설치하는 Oracle 작업으로 정리합니다. 관리자 신고 목록에서는 신고된 글의 삭제·비공개 상태를 확인할 수 있고, 권한이 있는 관리자만 별도 이력 화면을 열 수 있습니다.

### 9. 공개 독후감 목록·월별 선정 준비

8단계 적용 후 `BOOKLOG` 계정으로 [09-monthly-reading-selection.sql](db/oracle/09-monthly-reading-selection.sql)을 실행합니다. 이 스크립트는 공개 독후감 조회용 인덱스와 대상 월당 최대 한 편을 유지하는 제약을 추가합니다.

월별 선정 이력은 8단계의 `T_FEATURE`를 사용합니다. 조회수와 좋아요는 6단계의 `T_POST_VIEW`, `T_POST_LIKE`를 사용합니다.

### 10. 회독별 독서 구간 준비

9단계 적용 후 `BOOKLOG` 계정으로 [10-reading-segments.sql](db/oracle/10-reading-segments.sql)을 스크립트로 실행합니다. `T_READING_SEGMENT`를 만들고 회독마다 진행 중인 구간을 하나로 제한합니다. 기존 ‘읽는 중’ 회독은 날짜와 글을 보존한 채 ‘중지’로 전환합니다. ‘다시 읽기 시작’을 누르면 그날부터 새 구간이 기록됩니다.

### 11. 신고·제재 이력 자동 정리

10단계 적용 후 **관리자 계정**으로 `FREEPDB1`에 접속해 [11-report-retention.sql](db/oracle/11-report-retention.sql)을 스크립트로 실행합니다. 신고 당사자와 관리자 조치 이력의 만료 시각은 탈퇴 시각에서 89일 뒤입니다. 기존 이력도 이 기준으로 앞당기고, Oracle Scheduler가 5분 간격으로 만료 자료를 정리합니다.

설치 결과에서 `BOOKLOG_HISTORY_PURGE_JOB`의 `ENABLED`가 `TRUE`이고 다음 실행 시각이 표시되는지 확인합니다. Oracle이 중단되면 정리도 중단되므로, 재가동 뒤 작업 실행 결과를 확인합니다. 로그인 상태 유지를 선택하면 해당 브라우저에서 최대 400일 동안 복원할 수 있습니다. 로그아웃·정지·탈퇴 시 관련 인증은 폐기됩니다.

## 프로젝트 구조

```text
.
├── db/oracle/                    # Oracle 설치·갱신과 테스트 데이터 SQL
├── docs/                         # 요구사항, 설계 문서, 다이어그램
├── guides/                       # 커밋 정책, 구현 가이드
├── src/main/java/booklog/
│   ├── framework/                # 공통 요청 처리·주소 매핑·인증
│   ├── controller/               # 화면 요청 처리
│   ├── member/                   # 회원·인증 DAO, Service, VO
│   ├── book/                     # 도서 등록 요청 DAO, YES24 연동, 표지 저장, 도서 VO
│   ├── shelf/                    # 서재·회독 DAO, Service, VO
│   ├── reading/                  # 독후감·리뷰·별점 DAO와 화면 처리
│   ├── quote/                    # 글귀·사용자 반응 DAO와 화면 처리
│   ├── admin/                    # 관리자 회원·요청·공통 도서와 파일 정리
│   └── util/                     # Oracle 연결과 비밀번호 해시
├── src/main/webapp/
│   ├── assets/                   # CSS, JavaScript
│   ├── member/                   # 로그인 JSP
│   ├── WEB-INF/
│   │   ├── book/                 # 도서 검색, 공개 상세, 등록 요청 JSP
│   │   ├── member/               # 회원가입, 내 정보, 탈퇴 JSP
│   │   ├── shelf/                # 서재·회독 JSP
│   │   ├── reading/              # 독후감·리뷰·별점 JSP
│   │   ├── quote/                # 글귀 목록·순위·등록·삭제 JSP
│   │   ├── admin/                # 관리자 회원·등록 요청·공통 도서 JSP
│   │   ├── tags/                 # 공통 JSP 태그
│   │   └── web.xml                # 웹 애플리케이션 설정
│   └── index.jsp
└── README.md
```

## 프로젝트 진행 순서

1. 요구사항 및 기능명세서 작성
2. 유스케이스 다이어그램 작성
3. 화면 설계
4. ERD 및 테이블 설계
5. 클래스 다이어그램 작성
6. 시퀀스 다이어그램 작성
7. 기능 구현
8. 테스트 및 오류 수정

## 자료와 작성 위치

| 순서 | 위치 | 파일명 | 용도 | 이슈번호 |
| --- | --- | --- | --- | --- |
| - | [guides/](guides/) | [commit-policy.md](guides/commit-policy.md) | 커밋 메시지 정책 | - |
| - | [guides/](guides/) | [implementation-guide.md](guides/implementation-guide.md) | 기능 구현 공통 규칙 | - |
| 1 | [docs/00_SRS/](docs/00_SRS/) | [요구사항·기능명세서 v6.1](docs/00_SRS/%EC%9A%94%EA%B5%AC%EC%82%AC%ED%95%AD%26%EA%B8%B0%EB%8A%A5%EB%AA%85%EC%84%B8%EC%84%9C_v.6.1.xlsx) | 요구사항 및 기능명세 | [#1](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/1) |
| 2 | [docs/01_UseCase/](docs/01_UseCase/) | [UseCase_v.2.png](docs/01_UseCase/UseCase_v.2.png) | 사용자별 기능과 시스템의 관계 | [#2](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/2) |
| 3 | [docs/02_StoryBoard/](docs/02_StoryBoard/) | [화면설계서 v6.1](docs/02_StoryBoard/%ED%99%94%EB%A9%B4%EC%84%A4%EA%B3%84%EC%84%9C.md) · [화면디자인 PNG v4](docs/02_StoryBoard/%ED%99%94%EB%A9%B4%EB%8B%A4%EC%9E%90%EC%9D%B8v.4/%ED%99%94%EB%A9%B4%EB%94%94%EC%9E%90%EC%9D%B8v.4.png) · [Figma 전체 화면 디자인 v4](https://www.figma.com/design/tmFU3v51azApeajGWcxRGD/?node-id=90-43) · [Figma 전체 화면설계서 v4](https://www.figma.com/design/tmFU3v51azApeajGWcxRGD/?node-id=96-1070) | 화면 구성 및 이동 흐름 | [#3](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/3) |
| 4 | [docs/03_ERD/](docs/03_ERD/) | [개념 ERD v3.0](docs/03_ERD/ERD_v.3/%EA%B0%9C%EB%85%90ERD%20v3.drawio.png.png) · [논리·물리 ERD v3.0](docs/03_ERD/ERD_v.3/%EB%85%BC%EB%A6%ACERD%20v3.drawio.png.png) · [테이블 정의서 v2.1](docs/03_ERD/%ED%85%8C%EC%9D%B4%EB%B8%94%EC%A0%95%EC%9D%98%EC%84%9C.md) | 데이터·테이블 관계 설계 · [Oracle 스키마 SQL](db/oracle/02-schema.sql) | [#5](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/5) |
| 5 | [docs/04_ClassDiagram/](docs/04_ClassDiagram/) | [클래스 다이어그램 v3.0](docs/04_ClassDiagram/%ED%81%B4%EB%9E%98%EC%8A%A4%EB%8B%A4%EC%9D%B4%EC%96%B4%EA%B7%B8%EB%9E%A8v3.drawio.png) | 클래스의 역할과 관계 설계 | [#6](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/6) |
| 6 | [docs/05_SequentialDiagram/](docs/05_SequentialDiagram/) | [시퀀스 다이어그램 v3.0](docs/05_SequentialDiagram/SequentialDiagramv3.drawio.png.drawio.png) | 기능별 요청과 처리 흐름 설계 | [#7](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/7) |
| 7 | [src/main](src/main) | [기능 구현 이슈 - 관련 소스 참조](#기능-구현-이슈) | Servlet, JSP 및 기능별 구현 | [기능 구현 이슈 참조](#기능-구현-이슈) |
| 8 | [docs/](docs/) | [BOOKLOG 테스트 결과서](docs/BOOKLOG%20%ED%85%8C%EC%8A%A4%ED%8A%B8%20%EA%B2%B0%EA%B3%BC%EC%84%9C.md) | 7.1~7.9 및 #25 최종 테스트 완료 · 환경별 검증 범위는 결과서 참조 | [#27 완료](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/27) · [보완 PR #28](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/pull/28) |

## 기능 구현 이슈

| 순서 | 이슈 제목 | 작업 범위 | 관련 소스 및 변경 파일 | 작업 브랜치 | 상태 | 이슈 |
| --- | --- | --- | --- | --- | --- | --- |
| 7.1 | [구현] BOOKLOG 웹 프로젝트 초기 설정 및 로그인 화면 연결 | Eclipse·Tomcat 설정, 공통 요청 처리 구조, `/login.do` 연결 | [Controller.java](src/main/java/booklog/controller/Controller.java) · [LoginController.java](src/main/java/booklog/controller/LoginController.java) · [DispatcherServlet.java](src/main/java/booklog/framework/DispatcherServlet.java) · [HandlerMapping.java](src/main/java/booklog/framework/HandlerMapping.java) · [index.jsp](src/main/webapp/index.jsp) · [loginForm.jsp](src/main/webapp/member/loginForm.jsp) | `main` | 완료 | [#8](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/8) |
| 7.2 | [구현] BOOKLOG 회원가입·로그인 및 회원정보 관리 | 회원가입·중복 확인, Oracle 회원 저장·인증, 권한별 로그인 이동, 로그인 유지·로그아웃, 내 정보 조회·수정, 일반·정지 회원 본인 탈퇴 | [회원 DAO·Service·VO](src/main/java/booklog/member) · [회원 컨트롤러](src/main/java/booklog/controller) · [라우팅·인증](src/main/java/booklog/framework) · [DB 연결·비밀번호 해시](src/main/java/booklog/util) · [로그인 JSP](src/main/webapp/member/loginForm.jsp) · [회원 JSP](src/main/webapp/WEB-INF/member) · [CSS·JS](src/main/webapp/assets) · [PR #11 전체 변경 파일](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/pull/11/files) | `feature/member-management` | 완료 · `main` 병합 | [#9](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/9) |
| 7.3 | [구현] 내 서재 및 회독 관리 | 서재 검색·상태 필터·최근 편집순, 도서 담기·삭제, 상세에서 회독 상태·날짜 수정, 새 회독 시작, 탈퇴 시 서재·회독 정리 | [서재 컨트롤러](src/main/java/booklog/controller/BookshelfController.java) · [서재 DAO·Service·VO](src/main/java/booklog/shelf) · [공통 도서 VO](src/main/java/booklog/book/vo/Book.java) · [서재 JSP](src/main/webapp/WEB-INF/shelf) · [Oracle 스키마 SQL](db/oracle/02-schema.sql) · [PR #12 전체 변경 파일](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/pull/12/files) | `feature/bookshelf-reading` | 완료 · `main` 병합 | [#10](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/10) |
| 7.4 | [구현] 도서 검색 및 등록 요청 | YES24 검색·공개 상세·서재 담기, 없는 책 등록 요청·표지 첨부, 요청 상태 조회·보완 재요청 | [도서 DAO·Service·VO](src/main/java/booklog/book) · [도서 검색 컨트롤러](src/main/java/booklog/controller/BookSearchController.java) · [등록 요청 컨트롤러](src/main/java/booklog/controller/BookRequestController.java) · [도서 JSP](src/main/webapp/WEB-INF/book) · [Oracle 갱신 SQL](db/oracle/04-book-search-request.sql) · [PR #14 전체 변경 파일](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/pull/14/files) | `feature/book-search-request` | 완료 · `main` 병합 | [#13](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/13) |
| 7.5 | [구현] 독후감·리뷰·별점 관리 | 회독별 날짜별·최종 독후감, 내 서재 상세에서 리뷰·별점 편집 | [독후감·리뷰 소스](src/main/java/booklog/reading) · [Oracle SQL](db/oracle/05-reviews-ratings.sql) · [PR #16 전체 변경 파일](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/pull/16/files) | `feature/reviews-ratings` | 완료 · `main` 병합 | [#15](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/15) |
| 7.6 | [구현] 글귀 및 사용자 반응 | 도서별 글귀 작성·수정·삭제, 개인 저장·좋아요, 오늘 조회수·좋아요 및 급상승 순위 | [글귀 컨트롤러·DAO](src/main/java/booklog/quote) · [글귀 화면](src/main/webapp/WEB-INF/quote) · [Oracle SQL](db/oracle/06-quotes-reactions.sql) · [PR #18 전체 변경 파일](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/pull/18/files) | `feature/quotes-reactions` | 완료 · `main` 병합 | [#17](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/17) |
| 7.7 | [구현] 관리자 회원·도서 관리 | 회원 검색·상세·정지·해제·탈퇴, 등록 요청 승인·반려, 공통 도서 정보·표지 수정 | [관리자 소스](src/main/java/booklog/admin) · [관리자 화면](src/main/webapp/WEB-INF/admin) · [Oracle SQL](db/oracle/07-admin-members-books.sql) · [PR #20 전체 변경 파일](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/pull/20/files) | `feature/admin-members-books` | 완료 · `main` 병합 | [#19](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/19) |
| 7.8 | [구현] 신고 처리 및 추천 글귀 관리 | 공개 리뷰·독후감·글귀 신고, 관리자 처리와 조치 이력, 날짜별 추천 글귀 선정·해제 | [관리자 소스](src/main/java/booklog/admin) · [관리자 화면](src/main/webapp/WEB-INF/admin) · [Oracle SQL](db/oracle/08-reports-featured-quotes.sql) · [PR #22 전체 변경 파일](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/pull/22/files) | `feature/reports-featured-quotes` | 완료 · `main` 병합 | [#21](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/21) |
| 7.9 | [구현] 공개 독후감 목록 및 월별 독후감 선정 | 공개 독후감 전체 목록·정렬, 관리자 월별 선정·발표, 회원의 선정작·선정 이유 조회 | [독후감 소스](src/main/java/booklog/reading) · [월별 선정 소스](src/main/java/booklog/admin/MonthlyReadingDAO.java) · [Oracle SQL](db/oracle/09-monthly-reading-selection.sql) · [PR #24 전체 변경 파일](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/pull/24/files) | `feature/monthly-reading-selection` | 완료 · `main` 병합 | [#23](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/23) |
| 7.3 후속 | [개선] 회독별 독서 시작·중지·완독 및 독서 구간 기록 | 상태별 버튼, 날짜 자동 기록, 회독별 독서 구간 저장, 첫 완독 후 리뷰 작성 | [요구사항·기능명세서](docs/00_SRS/%EC%9A%94%EA%B5%AC%EC%82%AC%ED%95%AD%26%EA%B8%B0%EB%8A%A5%EB%AA%85%EC%84%B8%EC%84%9C_v.6.xlsx) · [화면설계서](docs/02_StoryBoard/%ED%99%94%EB%A9%B4%EC%84%A4%EA%B3%84%EC%84%9C.md) · [테이블 정의서](docs/03_ERD/%ED%85%8C%EC%9D%B4%EB%B8%94%EC%A0%95%EC%9D%98%EC%84%9C.md) · [Oracle 갱신 SQL](db/oracle/10-reading-segments.sql) · [PR #26 전체 변경 파일](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/pull/26/files) | `feature/reading-segments` | 완료 · `main` 병합 | [#25](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/25) |
