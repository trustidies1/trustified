/**
 * Memory Manager - Handles memory tracking and management
 * for the IDE's native operations.
 *
 * Part of the C++ backend for Android Studio Mobile.
 * Presented By RVK EDITION
 */

#include <string>
#include <cstdio>
#include <cstdlib>
#include <unistd.h>
#include <android/log.h>

#define LOG_TAG "RVK_MemoryManager"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

namespace rvk {

struct MemoryInfo {
    long total_kb;
    long free_kb;
    long available_kb;
    long buffers_kb;
    long cached_kb;
};

class MemoryManager {
public:
    static MemoryManager& getInstance() {
        static MemoryManager instance;
        return instance;
    }

    /**
     * Read current memory information from /proc/meminfo.
     */
    MemoryInfo getMemoryInfo() {
        MemoryInfo info = {0, 0, 0, 0, 0};
        FILE* file = fopen("/proc/meminfo", "r");
        if (!file) return info;

        char line[256];
        while (fgets(line, sizeof(line), file)) {
            if (sscanf(line, "MemTotal: %ld kB", &info.total_kb) == 1) continue;
            if (sscanf(line, "MemFree: %ld kB", &info.free_kb) == 1) continue;
            if (sscanf(line, "MemAvailable: %ld kB", &info.available_kb) == 1) continue;
            if (sscanf(line, "Buffers: %ld kB", &info.buffers_kb) == 1) continue;
            if (sscanf(line, "Cached: %ld kB", &info.cached_kb) == 1) continue;
        }
        fclose(file);
        return info;
    }

    /**
     * Get memory usage as a percentage.
     */
    float getMemoryUsagePercent() {
        MemoryInfo info = getMemoryInfo();
        if (info.total_kb == 0) return 0.0f;
        long used = info.total_kb - info.available_kb;
        return (static_cast<float>(used) / static_cast<float>(info.total_kb)) * 100.0f;
    }

    /**
     * Check if system is under memory pressure.
     */
    bool isLowMemory() {
        return getMemoryUsagePercent() > 90.0f;
    }

    /**
     * Get memory info as a formatted string.
     */
    std::string getMemoryInfoString() {
        MemoryInfo info = getMemoryInfo();
        char buf[512];
        snprintf(buf, sizeof(buf),
            "Total: %ld MB\n"
            "Free: %ld MB\n"
            "Available: %ld MB\n"
            "Buffers: %ld MB\n"
            "Cached: %ld MB\n"
            "Usage: %.1f%%",
            info.total_kb / 1024,
            info.free_kb / 1024,
            info.available_kb / 1024,
            info.buffers_kb / 1024,
            info.cached_kb / 1024,
            getMemoryUsagePercent()
        );
        return std::string(buf);
    }

private:
    MemoryManager() = default;
};

} // namespace rvk
