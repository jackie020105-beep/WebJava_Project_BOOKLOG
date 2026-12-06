# BOOKLOG - 개인 독서 기록 웹서비스

책을 등록하고 독서 상태, 별점, 독후감 등 독서 기록을 관리하는 웹서비스입니다.

## 개발 환경과 로컬 실행

- IDE: Eclipse
- JDK: Java 21
- 서버: Apache Tomcat 11
- 웹 프로젝트 설정: Dynamic Web Module 6.1
- 구현 기술: Java Servlet, JSP, JDBC, Oracle

1. 저장소를 클론하고 Eclipse에서 **File → Import → Existing Projects into Workspace**를 선택합니다.
2. 클론한 저장소를 선택해 `BOOKLOG` 프로젝트를 가져옵니다.
3. Eclipse의 **Server → Runtime Environments**에서 로컬에 설치한 **Apache Tomcat v11.0**을 등록하고 JDK 21을 선택합니다.
4. `src/main/webapp/index.jsp`를 우클릭한 뒤 **Run As → Run on Server**를 선택합니다.

기본 포트 `8080`에서 다음 주소로 화면을 확인할 수 있습니다.

| 화면 | 주소 |
| --- | --- |
| BOOKLOG 첫 화면 | `http://localhost:8080/BOOKLOG/index.jsp` |
| 로그인 화면 | `http://localhost:8080/BOOKLOG/login.do` |

## 프로젝트 구조

> 현재 구성된 파일과 기능 구현에 사용할 예정 디렉터리를 함께 표시합니다.

```text
.
├── docs/                              # 요구사항·기능명세, 화면 설계, ERD, 클래스·시퀀스 다이어그램
├── guides/
│   ├── commit-policy.md               # 커밋 메시지 정책
│   └── implementation-guide.md        # 기능 구현 공통 규칙
├── src/main/java/booklog/
│   ├── framework/                     # DispatcherServlet, HandlerMapping
│   ├── controller/                    # *.do 요청 처리, Service 호출, 화면 이동
│   ├── member/                        # 회원가입, 로그인, 회원정보 관리
│   ├── book/                          # 공통 도서, YES24 도서 검색, 도서 등록 요청
│   ├── shelf/                         # 내 서재에 담은 도서 관리
│   ├── reading/                       # 회독별 독서 상태와 날짜 관리
│   ├── post/                          # 독후감, 리뷰, 글귀 등 게시물 관리
│   ├── admin/                         # 도서 등록 요청 검토, 신고 처리 등 관리자 기능
│   └── util/                          # Oracle 연결 등 공통 유틸리티
├── src/main/webapp/
│   ├── WEB-INF/                       # web.xml 등 웹 프로젝트 설정
│   ├── member/                        # 로그인, 회원가입, 내 정보 JSP
│   ├── book/                          # 도서 찾기, 공개 도서 상세, 등록 요청 JSP
│   ├── shelf/                         # 내 서재 목록·상세 JSP
│   ├── reading/                       # 회독 상태·날짜 수정 JSP
│   ├── post/                          # 독후감, 리뷰, 글귀 JSP
│   ├── admin/                         # 관리자 JSP
│   ├── css/                           # 화면 스타일
│   ├── js/                            # 화면 동작과 입력 검증
│   └── index.jsp                      # 웹서비스 진입 페이지
└── README.md
```

각 기능 패키지는 필요한 범위에서 `vo/`, `dao/`, `service/`로 나눕니다.
예를 들어 `member/vo/`는 회원 데이터, `member/dao/`는 Oracle 조회·저장,
`member/service/`는 회원가입과 로그인 처리를 담당합니다.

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
| 1 | [docs/00_SRS/](docs/00_SRS/) | [요구사항&기능명세서_v.5.4.xlsx](docs/00_SRS/%EC%9A%94%EA%B5%AC%EC%82%AC%ED%95%AD%26%EA%B8%B0%EB%8A%A5%EB%AA%85%EC%84%B8%EC%84%9C_v.5.4.xlsx) | 요구사항 및 기능명세 | [#1](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/1) |
| 2 | [docs/01_UseCase/](docs/01_UseCase/) | [UseCase_v.2.png](docs/01_UseCase/UseCase_v.2.png) | 사용자별 기능과 시스템의 관계 | [#2](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/2) |
| 3 | [docs/02_StoryBoard/](docs/02_StoryBoard/) | [화면설계서.md (v5)](docs/02_StoryBoard/%ED%99%94%EB%A9%B4%EC%84%A4%EA%B3%84%EC%84%9C.md), [화면 디자인 v4 · 개정 화면](https://www.figma.com/design/tmFU3v51azApeajGWcxRGD/?node-id=234-1267) · [PNG](docs/02_StoryBoard/화면디자인v.4/화면디자인v.4.png) | 화면 구성 및 이동 흐름 설계 | [#3](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/3) |
| 4 | [docs/03_ERD/](docs/03_ERD/) | [개념 ERD v1.1](docs/03_ERD/ERD_v.2/%EA%B0%9C%EB%85%90ERD%20v1.1.drawio.png), [논리·물리 ERD v1.2](docs/03_ERD/ERD_v.2/%EB%85%BC%EB%A6%ACERD%20v1.2.drawio.png), [테이블 정의서 v1.2](docs/03_ERD/%ED%85%8C%EC%9D%B4%EB%B8%94%EC%A0%95%EC%9D%98%EC%84%9C.md) | 데이터와 테이블 관계 설계 · [Oracle 서재 SQL](docs/03_ERD/bookshelf-reading.sql) | [#5](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/5) |
| 5 | [docs/04_ClassDiagram/](docs/04_ClassDiagram/) | [클래스다이어그램v2.drawio.png](docs/04_ClassDiagram/%ED%81%B4%EB%9E%98%EC%8A%A4%EB%8B%A4%EC%9D%B4%EC%96%B4%EA%B7%B8%EB%9E%A8v2.drawio.png) | 클래스의 역할과 관계 설계 | [#6](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/6) |
| 6 | [docs/05_SequentialDiagram/](docs/05_SequentialDiagram/) | [SequentialDiagramv2.drawio.png](docs/05_SequentialDiagram/SequentialDiagramv2.drawio.png) | 기능별 요청과 처리 흐름 설계 | [#7](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/7) |
| 7 | [src/main](src/main) | [기능 구현 이슈 - 관련 소스 참조](#기능-구현-이슈) | Servlet, JSP 및 기능별 구현 | [기능 구현 이슈 참조](#기능-구현-이슈) |
| 8 | 작성 예정 | 테스트 결과서 | 기능 및 예외 동작 검증 | - |

## 기능 구현 이슈

| 순서 | 이슈 제목 | 작업 범위 | 관련 소스 | 작업 브랜치 | 상태 | 이슈 |
| --- | --- | --- | --- | --- | --- | --- |
| 7.1 | [구현] BOOKLOG 웹 프로젝트 초기 설정 및 로그인 화면 연결 | Eclipse·Tomcat 설정, 공통 요청 처리 구조, `/login.do` 연결 | [Controller.java](src/main/java/booklog/controller/Controller.java) · [LoginController.java](src/main/java/booklog/controller/LoginController.java) · [DispatcherServlet.java](src/main/java/booklog/framework/DispatcherServlet.java) · [HandlerMapping.java](src/main/java/booklog/framework/HandlerMapping.java) · [index.jsp](src/main/webapp/index.jsp) · [loginForm.jsp](src/main/webapp/member/loginForm.jsp) | `main` | 완료 | [#8](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/8) |
| 7.2 | [구현] BOOKLOG 회원가입·로그인 및 회원정보 관리 | Oracle 회원 저장·인증, 로그인 유지·로그아웃, 내 정보 조회·수정·탈퇴, 회원 화면 구현 | - | `feature/member-management` | 진행 중 | [#9](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/9) |
| 7.3 | [구현] 내 서재 및 회독 관리 | 서재 검색·목록·상세, 도서 담기·삭제, 회독 상태·날짜 편집, 탈퇴 시 서재·회독 정리 | - | `feature/bookshelf-reading` | 진행 중 | [#10](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/10) |
| 7.4 | [구현] 도서 검색 및 등록 요청 | YES24 검색, 공개 도서 상세, 없는 책 등록 요청 및 진행 상태 조회 | - | `feature/book-search-request` | 예정 | - |
| 7.5 | [구현] 독후감·리뷰·별점 관리 | 날짜별·최종 독후감, 공개 리뷰와 별점 작성·수정 | - | `feature/reviews-ratings` | 예정 | - |
| 7.6 | [구현] 글귀 및 사용자 반응 | 글귀 작성·저장, 좋아요, 글귀 순위 조회 | - | `feature/quotes-reactions` | 예정 | - |
| 7.7 | [구현] 관리자 회원·도서 관리 | 회원 조회·관리, 도서 등록 요청 검토, 공통 도서 수정 | - | `feature/admin-members-books` | 예정 | - |
| 7.8 | [구현] 신고 처리 및 추천 글귀 관리 | 신고 접수·처리, 경고·제재 이력, 추천 글귀 선정 | - | `feature/reports-featured-quotes` | 예정 | - |
