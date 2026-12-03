# BOOKLOG - 개인 독서 기록 웹서비스

책을 등록하고 독서 상태, 별점, 독후감 등 독서 기록을 관리하는 웹서비스입니다.

## 프로젝트 구조

> 구현을 시작하기 전의 예정 구조입니다. 구현이 진행되면 실제 구조에 맞게 갱신합니다.

```text
.
├── docs/                              # 요구사항·기능명세, 화면 설계, ERD, 클래스·시퀀스 다이어그램
├── guides/                            # 커밋 메시지 정책
├── src/main/java/kr/ac/kopo/booklog/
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
│   ├── WEB-INF/                       # web.xml, 라이브러리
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

## 자료와 작성 위치

| 순서 | 위치 | 파일명 | 용도 | 이슈번호 |
| --- | --- | --- | --- | --- |
| - | [guides/](guides/) | [commit-policy.md](guides/commit-policy.md) | 커밋 메시지 정책 | - |
| 1 | [docs/00_SRS/](docs/00_SRS/) | [요구사항&기능명세서_v.5.3.xlsx](docs/00_SRS/%EC%9A%94%EA%B5%AC%EC%82%AC%ED%95%AD%26%EA%B8%B0%EB%8A%A5%EB%AA%85%EC%84%B8%EC%84%9C_v.5.3.xlsx) | 요구사항 및 기능명세 | [#1](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/1) |
| 2 | [docs/01_UseCase/](docs/01_UseCase/) | [UseCase_v.2.png](docs/01_UseCase/UseCase_v.2.png) | 사용자별 기능과 시스템의 관계 | [#2](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/2) |
| 3 | [docs/02_StoryBoard/](docs/02_StoryBoard/) | [화면설계서.md (v4)](docs/02_StoryBoard/%ED%99%94%EB%A9%B4%EC%84%A4%EA%B3%84%EC%84%9C.md), [화면디자인v.3.png](docs/02_StoryBoard/%ED%99%94%EB%A9%B4%EB%94%94%EC%9E%90%EC%9D%B8v.3/%ED%99%94%EB%A9%B4%EB%94%94%EC%9E%90%EC%9D%B8v.3.png) | 화면 구성 및 이동 흐름 설계 | [#3](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/3) |
| 4 | [docs/03_ERD/](docs/03_ERD/) | [개념 ERD v1.1](docs/03_ERD/ERD_v.2/%EA%B0%9C%EB%85%90ERD%20v1.1.drawio.png), [논리·물리 ERD v1.1](docs/03_ERD/ERD_v.2/%EB%85%BC%EB%A6%ACERD%20v1.1.drawio.png), [테이블정의서.md](docs/03_ERD/%ED%85%8C%EC%9D%B4%EB%B8%94%EC%A0%95%EC%9D%98%EC%84%9C.md) | 데이터와 테이블 관계 설계 | [#5](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/5) |
| 5 | [docs/04_ClassDiagram/](docs/04_ClassDiagram/) | [클래스다이어그램v2.drawio.png](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/blob/main/docs/04_ClassDiagram/%ED%81%B4%EB%9E%98%EC%8A%A4%EB%8B%A4%EC%9D%B4%EC%96%B4%EA%B7%B8%EB%9E%A8v2.drawio.png) | 클래스의 역할과 관계 설계 | [#6](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/6) |
| 6 | [docs/05_SequentialDiagram/](docs/05_SequentialDiagram/) | [SequentialDiagramv2.drawio.png](docs/05_SequentialDiagram/SequentialDiagramv2.drawio.png) | 기능별 요청과 처리 흐름 설계 | [#7](https://github.com/jackie020105-beep/WebJava_Project_BOOKLOG/issues/7) |
| 7 | 작성 예정 | 소스 코드 | 설계를 바탕으로 기능 구현 | - |
| 8 | 작성 예정 | 테스트 결과서 | 기능 및 예외 동작 검증 | - |

## 프로젝트 진행 순서

1. 요구사항 및 기능명세서 작성
2. 유스케이스 다이어그램 작성
3. 화면 설계
4. ERD 및 테이블 설계
5. 클래스 다이어그램 작성
6. 시퀀스 다이어그램 작성
7. 기능 구현
8. 테스트 및 오류 수정
