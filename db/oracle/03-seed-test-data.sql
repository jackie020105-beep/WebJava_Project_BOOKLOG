INSERT INTO t_book (source_code, title, author, publisher)
SELECT 'MANUAL', 'BOOKLOG 테스트 도서', '테스트 저자', '테스트 출판사'
FROM dual
WHERE NOT EXISTS (
    SELECT 1 FROM t_book
    WHERE title = 'BOOKLOG 테스트 도서' AND author = '테스트 저자'
);

COMMIT;
