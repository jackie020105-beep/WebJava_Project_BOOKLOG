package booklog.book.service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

public final class Yes24Client {
    private static final String GOODS_ENDPOINT = "https://apis.yes24.com/v1/goods/";
    private static final String PRODUCT_BASE_URL = "https://www.yes24.com/product/goods/";
    private static final Pattern ITEM_ID = Pattern.compile("[1-9][0-9]{0,18}");
    private static final int PAGE_SIZE = 20;
    private static final long DETAIL_CACHE_TTL = Duration.ofMinutes(10).toNanos();
    private static final int MAX_CACHED_DETAILS = 256;

    private final Map<String, CachedDetail> details = new LinkedHashMap<>(16, 0.75f, true);

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .build();

    public enum Status {
        OK, NOT_FOUND, LIMITED, NOT_CONFIGURED, UNAVAILABLE
    }

    public record SearchBook(String itemId, String title, String author, String publisher,
                             String coverUrl, String productUrl) {
    }

    public record SearchResult(Status status, List<SearchBook> items, int page, long totalCount) {
        public boolean hasNextPage() {
            return (long) page * PAGE_SIZE < totalCount;
        }
    }

    public record BookDetail(SearchBook book, String isbn13, String publishDate, String introduction) {
    }

    public record DetailResult(Status status, BookDetail book) {
    }

    private record CachedDetail(BookDetail book, long expiresAt) {
    }

    private record ApiResponse(int statusCode, String body) {
    }

    public SearchResult search(String query, int page) {
        ApiResponse response = get(searchUri(query, page));
        return decode(response.statusCode(), response.body(), page);
    }

    public DetailResult detail(String itemId) {
        if (!validItemId(itemId)) {
            return new DetailResult(Status.NOT_FOUND, null);
        }
        Optional<BookDetail> cached = cachedDetail(itemId);
        if (cached.isPresent()) {
            return new DetailResult(Status.OK, cached.get());
        }
        ApiResponse response = get(detailUri(itemId));
        DetailResult result = decodeDetail(response.statusCode(), response.body(), itemId);
        if (result.status() == Status.OK) {
            synchronized (details) {
                details.put(itemId, new CachedDetail(result.book(), System.nanoTime() + DETAIL_CACHE_TTL));
                if (details.size() > MAX_CACHED_DETAILS) {
                    details.remove(details.keySet().iterator().next());
                }
            }
        }
        return result;
    }

    public Optional<BookDetail> cachedDetail(String itemId) {
        synchronized (details) {
            CachedDetail cached = details.get(itemId);
            if (cached != null && cached.expiresAt() - System.nanoTime() > 0) {
                return Optional.of(cached.book());
            }
            details.remove(itemId);
            return Optional.empty();
        }
    }

    private ApiResponse get(URI uri) {
        String key = System.getenv("BOOKLOG_YES24_API_KEY");
        if (key == null || key.isBlank()) {
            return new ApiResponse(401, "");
        }
        try {
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(8))
                    .header("Accept", "application/json")
                    .header("X-Api-Key", key.strip())
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new ApiResponse(response.statusCode(), response.body());
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            return new ApiResponse(503, "");
        } catch (IOException | IllegalArgumentException error) {
            return new ApiResponse(503, "");
        }
    }

    public static boolean validItemId(String value) {
        return value != null && ITEM_ID.matcher(value).matches();
    }

    static URI searchUri(String query, int page) {
        return URI.create(GOODS_ENDPOINT + "itemList?query=" + URLEncoder.encode(query, StandardCharsets.UTF_8)
                + "&category=BOOK&detail=N&page=" + page + "&pageSize=" + PAGE_SIZE);
    }

    static URI detailUri(String itemId) {
        return URI.create(GOODS_ENDPOINT + "itemDetail?searchType=ItemId&query=" + itemId + "&detail=N");
    }

    static SearchResult decode(int statusCode, String responseBody, int page) {
        Status status = responseStatus(statusCode, responseBody, true);
        if (status != Status.OK || statusCode == 404) {
            return new SearchResult(status, List.of(), page, 0);
        }

        try {
            JsonObject data = responseData(responseBody);
            JsonArray items = data.getAsJsonArray("items");
            List<SearchBook> books = new ArrayList<>();
            for (JsonElement element : items) {
                SearchBook book = asBook(element);
                if (book != null) {
                    books.add(book);
                }
            }
            String count = text(data, "totalCount");
            long totalCount = count.isEmpty() ? books.size() : Long.parseLong(count);
            return new SearchResult(Status.OK, List.copyOf(books), page, Math.max(0, totalCount));
        } catch (JsonParseException | IllegalStateException | NumberFormatException error) {
            return new SearchResult(Status.UNAVAILABLE, List.of(), page, 0);
        }
    }

    static DetailResult decodeDetail(int statusCode, String responseBody, String itemId) {
        Status status = responseStatus(statusCode, responseBody, false);
        if (status != Status.OK) {
            return new DetailResult(status, null);
        }

        try {
            JsonArray items = responseData(responseBody).getAsJsonArray("items");
            for (JsonElement element : items) {
                SearchBook book = asBook(element);
                if (book == null || !itemId.equals(book.itemId())) {
                    continue;
                }
                JsonObject item = element.getAsJsonObject();
                JsonElement content = item.get("contentDetail");
                String introduction = content != null && content.isJsonObject()
                        ? text(content.getAsJsonObject(), "bookIntroduction") : "";
                return new DetailResult(Status.OK,
                        new BookDetail(book, text(item, "isbn13"), text(item, "publishDate"), introduction));
            }
            return new DetailResult(Status.NOT_FOUND, null);
        } catch (JsonParseException | IllegalStateException error) {
            return new DetailResult(Status.UNAVAILABLE, null);
        }
    }

    private static Status responseStatus(int status, String body, boolean search) {
        return switch (status) {
            case 200 -> Status.OK;
            case 401, 403 -> Status.NOT_CONFIGURED;
            case 429 -> Status.LIMITED;
            case 404 -> {
                String code;
                try {
                    code = text(JsonParser.parseString(body).getAsJsonObject(), "errorCode");
                } catch (JsonParseException | IllegalStateException error) {
                    yield Status.UNAVAILABLE;
                }
                if (search && "SEARCH_001".equals(code)) {
                    yield Status.OK;
                }
                if (!search && ("GOODS_001".equals(code) || "GOODS_002".equals(code))) {
                    yield Status.NOT_FOUND;
                }
                yield Status.UNAVAILABLE;
            }
            default -> Status.UNAVAILABLE;
        };
    }

    private static JsonObject responseData(String body) {
        JsonObject response = JsonParser.parseString(body).getAsJsonObject();
        JsonElement value = response.get("data");
        if (!"true".equals(text(response, "success")) || value == null || !value.isJsonObject()) {
            throw new IllegalStateException("Missing YES24 data");
        }
        JsonObject data = value.getAsJsonObject();
        if (!data.has("items") || !data.get("items").isJsonArray()) {
            throw new IllegalStateException("Missing YES24 items");
        }
        return data;
    }

    private static SearchBook asBook(JsonElement element) {
        if (!element.isJsonObject()) {
            return null;
        }
        JsonObject item = element.getAsJsonObject();
        String id = text(item, "itemId");
        String title = text(item, "title");
        if (!validItemId(id) || title.isBlank()) {
            return null;
        }
        return new SearchBook(id, title, text(item, "author"), text(item, "publisher"),
                yes24Cover(text(item, "cover")), PRODUCT_BASE_URL + id);
    }

    private static String text(JsonObject object, String name) {
        JsonElement value = object.get(name);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
    }

    private static String yes24Cover(String rawUrl) {
        try {
            URI url = URI.create(rawUrl);
            if ("https".equalsIgnoreCase(url.getScheme()) && "image.yes24.com".equalsIgnoreCase(url.getHost())
                    && url.getUserInfo() == null && (url.getPort() == -1 || url.getPort() == 443)) {
                return url.toASCIIString();
            }
        } catch (IllegalArgumentException error) {
            return "";
        }
        return "";
    }
}
