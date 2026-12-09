package com.tripcraft.integration;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

public final class ProviderHttp {
    private static final int MAX_RESPONSE_BYTES = 1_048_576;
    private ProviderHttp() { }

    public static RestClient client(String origin) {
        URI uri = URI.create(origin);
        if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null
                || uri.getQuery() != null || uri.getFragment() != null || !uri.getPath().isEmpty() && !uri.getPath().equals("/")) {
            throw new IllegalArgumentException("Provider configuration requires a trusted HTTPS origin.");
        }
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).followRedirects(HttpClient.Redirect.NEVER).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(4));
        return RestClient.builder().baseUrl(origin).requestFactory(factory)
                .requestInterceptor((request, body, execution) -> {
                    var response = execution.execute(request, body);
                    try {
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            return response;
                        }
                        byte[] payload = response.getBody().readNBytes(MAX_RESPONSE_BYTES + 1);
                        if (payload.length > MAX_RESPONSE_BYTES) {
                            throw new IOException("Provider response exceeds the payload limit");
                        }
                        return new BufferedResponse(response, payload);
                    } catch (IOException | RuntimeException error) {
                        response.close();
                        throw error;
                    }
                })
                .defaultStatusHandler(status -> !status.is2xxSuccessful(), (request, response) -> {
                    throw new org.springframework.web.client.RestClientResponseException("Provider request failed",
                            response.getStatusCode().value(), "", response.getHeaders(), new byte[0], null);
                }).build();
    }

    private record BufferedResponse(ClientHttpResponse response, byte[] bytes) implements ClientHttpResponse {
        @Override public HttpStatusCode getStatusCode() throws IOException { return response.getStatusCode(); }
        @Override public String getStatusText() throws IOException { return response.getStatusText(); }
        @Override public HttpHeaders getHeaders() { return response.getHeaders(); }
        @Override public InputStream getBody() { return new ByteArrayInputStream(bytes); }
        @Override public void close() { response.close(); }
    }

    public static Map<?, ?> object(Object value) {
        if (value instanceof Map<?, ?> result) {
            return result;
        }
        throw new IllegalArgumentException("Invalid provider object");
    }

    public static List<?> list(Object value, int limit) {
        if (value instanceof List<?> result && result.size() <= limit) {
            return result;
        }
        throw new IllegalArgumentException("Invalid provider list");
    }

    public static double number(Object value, double minimum, double maximum) {
        double number = value instanceof Number numeric ? numeric.doubleValue()
                : value instanceof String text ? Double.parseDouble(text) : Double.NaN;
        if (!Double.isFinite(number) || number < minimum || number > maximum) {
            throw new IllegalArgumentException("Invalid provider number");
        }
        return number;
    }
}
