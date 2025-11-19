package com.example.workshoplibrary.component;

import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

public class ThreadServiceRegistry {
    private static final CopyOnWriteArrayList<ExecutorService> services = new CopyOnWriteArrayList<>();

    // 私有构造，防止实例化
    private ThreadServiceRegistry() {}

    /**
     * 向注册中心注册一个线程服务
     */
    public static void registerService(ExecutorService service) {
        if (service != null && !services.contains(service)) {
            services.add(service);
        }
    }

    /**
     * 从注册中心注销一个线程服务
     */
    public static void unregisterService(ExecutorService service) {
        services.remove(service);
    }

    /**
     * 安全关闭所有已注册的线程服务
     */
    public static void shutdownAllServices() {
        for (ExecutorService service : services) {
            if (!service.isShutdown()) {
                service.shutdown(); // 平缓关闭，不再接受新任务
                try {
                    // 等待一段时间让现有任务完成
                    if (!service.awaitTermination(5, TimeUnit.SECONDS)) {
                        // 如果超时，强制关闭
                        service.shutdownNow();
                    }
                } catch (InterruptedException e) {
                    service.shutdownNow();
                    Thread.currentThread().interrupt(); // 保留中断状态
                }
            }
        }
        services.clear(); // 清理注册列表
    }
}
