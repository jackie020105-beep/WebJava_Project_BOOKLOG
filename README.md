# BOOKLOG - 개인 독서 기록 웹서비스

BOOKLOG는 책을 서재에 담고 회독별 독서 상태와 날짜, 독후감, 리뷰, 별점, 글귀를 관리하는 웹서비스입니다.

현재 **회원가입·로그인 및 회원정보 관리(7.2)**가 `main`에 병합되었습니다. **내 서재 및 회독 관리(7.3)**는 [이슈 #10](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/10)에서 진행 중입니다.

## 현재 구현 기능

- Oracle에 회원 정보를 저장하고 아이디·닉네임·전화번호 중복을 검사합니다. 비밀번호는 솔트를 적용한 해시로 저장합니다.
- 로그인, 로그인 상태 유지, 로그아웃을 지원합니다. 로그인 후 일반 회원은 내 서재로, 관리자는 관리자 회원 목록으로 이동합니다.
- 일반 회원은 내 정보를 조회·수정할 수 있습니다. 회원정보 수정과 일반 회원 탈퇴에는 현재 비밀번호 확인이 필요합니다.
- 정지 회원은 전용 본인 확인을 거쳐 탈퇴할 수 있습니다. 본인 탈퇴 시 회원 계정과 인증 토큰을 삭제합니다.
- 로그인·회원가입·내 정보·회원정보 수정·탈퇴 화면에 입력 검증과 상태 안내를 적용했습니다.

## 개발 환경

| 항목 | 구성 |
| --- | --- |
| IDE | Eclipse |
| JDK | Java 21 |
| 웹 서버 | Apache Tomcat 11 |
| 프로젝트 설정 | Dynamic Web Module 6.1 |
| 구현 기술 | Java Servlet, JSP, JDBC |
| 데이터베이스 | Oracle Database |
| JDBC 드라이버 | `ojdbc17.jar` |

## 로컬 실행

1. 저장소를 클론합니다.
2. Eclipse에서 **File → Import → Existing Projects into Workspace**를 선택하고, 클론한 저장소의 `BOOKLOG` 프로젝트를 가져옵니다.
3. Eclipse의 **Server → Runtime Environments**에서 Apache Tomcat 11을 등록하고 JDK 21을 선택합니다.
4. Oracle의 `FREEPDB1`에 `BOOKLOG` 계정을 준비하고, [테이블 정의서](docs/03_ERD/테이블정의서.md)에 따라 `T_MEMBER`와 `T_AUTH_TOKEN`을 생성합니다. 현재 연결 주소는 `jdbc:oracle:thin:@//localhost:1521/FREEPDB1`입니다.
5. `ojdbc17.jar`를 프로젝트의 `src/main/webapp/WEB-INF/lib/`에 넣습니다.
6. Eclipse의 **Servers** 탭에서 Tomcat 서버의 실행 구성을 열고, **Environment** 탭에 `BOOKLOG_DB_PASSWORD`를 추가합니다. 값은 로컬 Oracle `BOOKLOG` 계정의 비밀번호입니다.
7. BOOKLOG 프로젝트를 Tomcat에 추가하고 서버를 시작합니다. `src/main/webapp/index.jsp`에서 **Run As → Run on Server**를 선택해도 됩니다.

기본 포트 `8080`에서 다음 주소로 접속할 수 있습니다.

| 화면 | 주소 |
| --- | --- |
| 프로젝트 진입 | `http://localhost:8080/BOOKLOG/index.jsp` |
| 로그인 | `http://localhost:8080/BOOKLOG/login.do` |
| 회원가입 | `http://localhost:8080/BOOKLOG/signup.do` |
| 내 서재 진입 화면 | `http://localhost:8080/BOOKLOG/myLibrary.do` |
| 내 정보 | `http://localhost:8080/BOOKLOG/myProfile.do` |
| 정지 계정 본인 확인 | `http://localhost:8080/BOOKLOG/suspendedWithdrawal.do` |
| 관리자 회원 목록 진입 화면 | `http://localhost:8080/BOOKLOG/adminMembers.do` |

## 프로젝트 구조

```text
.
├── docs/                          # 요구사항·기능명세, 화면 설계, ERD, 클래스·시퀀스 다이어그램
├── guides/
│   ├── commit-policy.md            # 커밋 메시지 정책
│   └── implementation-guide.md     # 기능 구현 공통 규칙
├── src/main/java/booklog/
│   ├── controller/                 # 로그인, 회원가입, 회원정보, 탈퇴 요청 처리
│   ├── framework/                  # 공통 요청 처리, 경로 매핑, 회원 인증
│   ├── member/
│   │   ├── dao/                    # 회원 및 인증 토큰 조회·저장
│   │   ├── service/                # 회원 기능과 로그인 유지 처리
│   │   └── vo/                     # 회원 정보와 인증 상태를 전달하는 객체
│   └── util/                       # Oracle 연결, 비밀번호 해시
├── src/main/webapp/
│   ├── assets/
│   │   ├── css/member.css          # 회원 화면 공통 스타일
│   │   └── js/member-fields.js      # 가입·수정 입력 검증
│   ├── member/loginForm.jsp         # 로그인 화면
│   ├── WEB-INF/
│   │   ├── member/                 # 회원가입, 내 정보, 수정, 탈퇴 JSP
│   │   └── web.xml                 # 웹 애플리케이션 설정
│   └── index.jsp                   # 진입 페이지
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

| 순서 | 위치 | 파일명 | 용도 | 이슈 |
| --- | --- | --- | --- | --- |
| - | [guides/](guides/) | [commit-policy.md](guides/commit-policy.md) | 커밋 메시지 정책 | - |
| - | [guides/](guides/) | [implementation-guide.md](guides/implementation-guide.md) | 기능 구현 공통 규칙 | - |
| 1 | [docs/00_SRS/](docs/00_SRS/) | [요구사항&기능명세서_v.5.3.xlsx](docs/00_SRS/요구사항%26기능명세서_v.5.3.xlsx) | 요구사항 및 기능명세 | [#1](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/1) |
| 2 | [docs/01_UseCase/](docs/01_UseCase/) | [UseCase_v.2.png](docs/01_UseCase/UseCase_v.2.png) | 사용자별 기능과 시스템의 관계 | [#2](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/2) |
| 3 | [docs/02_StoryBoard/](docs/02_StoryBoard/) | [화면설계서.md](docs/02_StoryBoard/화면설계서.md) · [Figma 화면 디자인](https://www.figma.com/design/tmFU3v51azApeajGWcxRGD/?node-id=0-1) | 화면 구성 및 이동 흐름 | [#3](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/3) |
| 4 | [docs/03_ERD/](docs/03_ERD/) | [개념 ERD v1.1](docs/03_ERD/ERD_v.2/개념ERD%20v1.1.drawio.png) · [논리·물리 ERD v1.1](docs/03_ERD/ERD_v.2/논리ERD%20v1.1.drawio.png) · [테이블정의서.md](docs/03_ERD/테이블정의서.md) | 데이터와 테이블 관계 설계 | [#5](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/5) |
| 5 | [docs/04_ClassDiagram/](docs/04_ClassDiagram/) | [클래스다이어그램v2.drawio.png](docs/04_ClassDiagram/클래스다이어그램v2.drawio.png) | 클래스의 역할과 관계 | [#6](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/6) |
| 6 | [docs/05_SequentialDiagram/](docs/05_SequentialDiagram/) | [SequentialDiagramv2.drawio.png](docs/05_SequentialDiagram/SequentialDiagramv2.drawio.png) | 기능별 요청과 처리 흐름 | [#7](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/7) |
| 7 | [src/main/](src/main/) | [기능 구현 이슈](#기능-구현-이슈) | Servlet, JSP 및 기능별 구현 | [이슈 목록](#기능-구현-이슈) |
| 8 | 작성 예정 | 테스트 결과서 | 기능과 예외 동작 검증 | - |

## 기능 구현 이슈

| 순서 | 이슈 제목 | 작업 범위 | 관련 소스 | 작업 브랜치 | 상태 | 이슈 |
| --- | --- | --- | --- | --- | --- | --- |
| 7.1 | [구현] BOOKLOG 웹 프로젝트 초기 설정 및 로그인 화면 연결 | Eclipse·Tomcat 설정, 공통 요청 처리 구조, `/login.do` 연결 | [framework](src/main/java/booklog/framework) · [index.jsp](src/main/webapp/index.jsp) · [loginForm.jsp](src/main/webapp/member/loginForm.jsp) | `main` | 완료 | [#8](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/8) |
| 7.2 | [구현] BOOKLOG 회원가입·로그인 및 회원정보 관리 | Oracle 회원 저장·인증, 로그인 유지·로그아웃, 권한별 화면 이동, 내 정보 조회·수정, 일반·정지 회원 본인 탈퇴 | [member](src/main/java/booklog/member) · [controller](src/main/java/booklog/controller) · [회원 JSP](src/main/webapp/WEB-INF/member) | `feature/member-management` | 완료 | [#9](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/9) · [PR #11](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/pull/11) |
| 7.3 | [구현] 내 서재 및 회독 관리 | 서재 목록·상세, 도서 담기·삭제, 회독별 독서 상태·날짜 관리, 탈퇴 시 서재·회독 정리 | - | `feature/bookshelf-reading` | 진행 중 | [#10](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/10) |
| 7.4 | [구현] 도서 검색 및 등록 요청 | YES24 검색, 공개 도서 상세, 없는 책 등록 요청 및 진행 상태 조회 | - | `feature/book-search-request` | 예정 | - |
| 7.5 | [구현] 독후감·리뷰·별점 관리 | 날짜별·최종 독후감, 공개 리뷰와 별점 작성·수정 | - | `feature/reviews-ratings` | 예정 | - |
| 7.6 | [구현] 글귀 및 사용자 반응 | 글귀 작성·저장, 좋아요, 글귀 순위 조회 | - | `feature/quotes-reactions` | 예정 | - |
| 7.7 | [구현] 관리자 회원·도서 관리 | 회원 조회·관리, 계정 정지 시 기존 인증 폐기, 도서 등록 요청 검토, 공통 도서 수정 | - | `feature/admin-members-books` | 예정 | - |
| 7.8 | [구현] 신고 처리 및 추천 글귀 관리 | 신고 접수·처리, 경고·제재 이력, 탈퇴자 최소 이력 보존·만료 처리, 추천 글귀 선정 | - | `feature/reports-featured-quotes` | 예정 | - |

회원 탈퇴 시 서재·회독은 [#10](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/10)에서, 독후감·리뷰·별점·글귀·반응·등록 요청 자료는 각 기능을 구현할 때 정리 절차에 연결합니다. 공통 도서와 다른 회원의 자료는 유지합니다.
