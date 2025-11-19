package com.example.workshoplibrary.service;

import com.example.workshoplibrary.Exception.ApiException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import okhttp3.*;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * 网络服务基类 - 使用OkHttp实现REST API调用
 */
public abstract class BaseApiService {
    private static final Logger logger = LoggerFactory.getLogger(BaseApiService.class);

    protected static final String BASE_URL = "http://localhost:8080/api/v1";
    protected static final String HTTPS_URL = "https://localhost:8080/api/v1";
    protected static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

    protected final OkHttpClient client;
    protected final ObjectMapper objectMapper;

    public BaseApiService() {
        this.client = createHttpClient();
        this.objectMapper = new ObjectMapper();
        // 注册 JavaTimeModule 以支持 Java 8 日期时间 API
        objectMapper.registerModule(new JavaTimeModule());
        // 禁用将日期序列化为时间戳的功能，使其输出易读的字符串格式
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    private OkHttpClient createHttpClient() {
        return new OkHttpClient.Builder()
                .connectTimeout(300, TimeUnit.SECONDS)
                .readTimeout(300, TimeUnit.SECONDS)
                .writeTimeout(300, TimeUnit.SECONDS)
                .addInterceptor(new LoggingInterceptor())
                .build();
    }

    /**
     * 执行GET请求
     */
    protected <T> T get(String url, Class<T> responseType) throws ApiException {
        Request request = new Request.Builder()
                .url(BASE_URL + url)
                .get()
                .build();

        return executeRequest(request, responseType);
    }

    protected <T> T get(String url, TypeReference<T> responseType) throws ApiException {
        Request request = new Request.Builder()
                .url(BASE_URL + url)
                .get()
                .build();

        return executeRequest(request, responseType);
    }

    /**
     * 执行POST请求
     */
    protected <T> T post(String url, Object requestBody, Class<T> responseType) throws ApiException {
        try {
            String json = objectMapper.writeValueAsString(requestBody);
            RequestBody body = RequestBody.create(json, JSON);

            Request request = new Request.Builder()
                    .url(BASE_URL + url)
                    .post(body)
                    .build();

            return executeRequest(request, responseType);
        } catch (Exception e) {
            throw new ApiException("序列化请求体失败", e);
        }
    }

    protected <T> T post(String url, Object requestBody, TypeReference<T> responseType) throws ApiException {
        try {
            String json = objectMapper.writeValueAsString(requestBody);
            RequestBody body = RequestBody.create(json, JSON);

            Request request = new Request.Builder()
                    .url(BASE_URL + url)
                    .post(body)
                    .build();

            return executeRequest(request, responseType);
        } catch (Exception e) {
            throw new ApiException("序列化请求体失败", e);
        }
    }

    /**
     * 执行PUT请求
     */
    protected <T> T put(String url, Object requestBody, Class<T> responseType) throws ApiException {
        try {
            String json = objectMapper.writeValueAsString(requestBody);
            RequestBody body = RequestBody.create(json, JSON);

            Request request = new Request.Builder()
                    .url(BASE_URL + url)
                    .put(body)
                    .build();

            return executeRequest(request, responseType);
        } catch (Exception e) {
            throw new ApiException("序列化请求体失败", e);
        }
    }

    /**
     * 执行DELETE请求
     */
    protected <T> T delete(String url, Class<T> responseType) throws ApiException {
        Request request = new Request.Builder()
                .url(BASE_URL + url)
                .delete()
                .build();

        return executeRequest(request, responseType);
    }

    /**
     * 执行请求并处理响应
     */
    private <T> T executeRequest(Request request, Class<T> responseType) throws ApiException {
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new ApiException("HTTP错误: " + response.code() + " - " + response.message());
            }

            ResponseBody body = response.body();
            if (body == null) {
                throw new ApiException("响应体为空");
            }

            String responseText = body.string();
            return objectMapper.readValue(responseText, responseType);

        } catch (IOException e) {
            throw new ApiException("网络请求失败", e);
        }
    }

    private <T> T executeRequest(Request request, TypeReference<T> responseType) throws ApiException {
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new ApiException("HTTP错误: " + response.code() + " - " + response.message());
            }

            ResponseBody body = response.body();
            if (body == null) {
                throw new ApiException("响应体为空");
            }

            String responseText = body.string();
            return objectMapper.readValue(responseText, responseType);

        } catch (IOException e) {
            throw new ApiException("网络请求失败", e);
        }
    }


    /**
     * 日志拦截器
     */
    private static class LoggingInterceptor implements Interceptor {
        @NotNull
        @Override
        public Response intercept(Chain chain) throws IOException {
            Request request = chain.request();
            long startTime = System.nanoTime();

            logger.debug("发送请求: {} {}", request.method(), request.url());

            Response response = chain.proceed(request);
            long elapsedTime = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startTime);

            logger.debug("收到响应: {} {} - {}ms",
                    response.code(), response.message(), elapsedTime);

            return response;
        }
    }
}
