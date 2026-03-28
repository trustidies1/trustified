/**
 * Process Manager - Handles long-running process management.
 * Part of the C++ backend for managing build processes,
 * daemon lifecycle, and inter-process communication.
 *
 * Presented By RVK EDITION
 */

#include <string>
#include <vector>
#include <map>
#include <mutex>
#include <thread>
#include <functional>
#include <unistd.h>
#include <sys/wait.h>
#include <signal.h>
#include <android/log.h>

#define LOG_TAG "RVK_ProcessManager"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace rvk {

struct ProcessInfo {
    pid_t pid;
    int stdout_fd;
    int stderr_fd;
    bool running;
    int exit_code;
    std::string command;
    std::string working_dir;
};

class ProcessManager {
public:
    static ProcessManager& getInstance() {
        static ProcessManager instance;
        return instance;
    }

    /**
     * Start a new process with the given command and environment.
     */
    pid_t startProcess(
        const std::string& command,
        const std::string& workingDir,
        const std::map<std::string, std::string>& envVars,
        std::function<void(const std::string&)> onOutput = nullptr
    ) {
        int stdout_pipe[2], stderr_pipe[2];

        if (pipe(stdout_pipe) == -1 || pipe(stderr_pipe) == -1) {
            LOGE("Failed to create pipes for process");
            return -1;
        }

        pid_t pid = fork();
        if (pid == -1) {
            LOGE("Failed to fork for command: %s", command.c_str());
            return -1;
        }

        if (pid == 0) {
            // Child process
            close(stdout_pipe[0]);
            close(stderr_pipe[0]);
            dup2(stdout_pipe[1], STDOUT_FILENO);
            dup2(stderr_pipe[1], STDERR_FILENO);
            close(stdout_pipe[1]);
            close(stderr_pipe[1]);

            chdir(workingDir.c_str());

            for (const auto& [key, value] : envVars) {
                setenv(key.c_str(), value.c_str(), 1);
            }

            execl("/bin/sh", "sh", "-c", command.c_str(), nullptr);
            _exit(127);
        }

        // Parent
        close(stdout_pipe[1]);
        close(stderr_pipe[1]);

        ProcessInfo info;
        info.pid = pid;
        info.stdout_fd = stdout_pipe[0];
        info.stderr_fd = stderr_pipe[0];
        info.running = true;
        info.exit_code = -1;
        info.command = command;
        info.working_dir = workingDir;

        {
            std::lock_guard<std::mutex> lock(mutex_);
            processes_[pid] = info;
        }

        // Start output reader thread if callback provided
        if (onOutput) {
            std::thread([this, pid, onOutput]() {
                readProcessOutput(pid, onOutput);
            }).detach();
        }

        LOGI("Started process %d: %s", pid, command.c_str());
        return pid;
    }

    /**
     * Terminate a process gracefully, then forcefully if needed.
     */
    bool terminateProcess(pid_t pid) {
        std::lock_guard<std::mutex> lock(mutex_);
        auto it = processes_.find(pid);
        if (it == processes_.end()) return false;

        // Try SIGTERM first
        kill(pid, SIGTERM);

        // Wait up to 5 seconds
        for (int i = 0; i < 50; i++) {
            int status;
            pid_t result = waitpid(pid, &status, WNOHANG);
            if (result == pid) {
                it->second.running = false;
                it->second.exit_code = WIFEXITED(status) ? WEXITSTATUS(status) : -1;
                cleanup(it->second);
                processes_.erase(it);
                return true;
            }
            usleep(100000); // 100ms
        }

        // Force kill
        kill(pid, SIGKILL);
        waitpid(pid, nullptr, 0);
        cleanup(it->second);
        processes_.erase(it);
        return true;
    }

    /**
     * Check if a process is still running.
     */
    bool isRunning(pid_t pid) {
        std::lock_guard<std::mutex> lock(mutex_);
        auto it = processes_.find(pid);
        if (it == processes_.end()) return false;

        int status;
        pid_t result = waitpid(pid, &status, WNOHANG);
        if (result == pid) {
            it->second.running = false;
            it->second.exit_code = WIFEXITED(status) ? WEXITSTATUS(status) : -1;
            return false;
        }
        return it->second.running;
    }

    /**
     * Get exit code for a completed process.
     */
    int getExitCode(pid_t pid) {
        std::lock_guard<std::mutex> lock(mutex_);
        auto it = processes_.find(pid);
        if (it == processes_.end()) return -1;
        return it->second.exit_code;
    }

    /**
     * Kill all managed processes.
     */
    void killAll() {
        std::lock_guard<std::mutex> lock(mutex_);
        for (auto& [pid, info] : processes_) {
            if (info.running) {
                kill(pid, SIGKILL);
                waitpid(pid, nullptr, WNOHANG);
                cleanup(info);
            }
        }
        processes_.clear();
    }

private:
    ProcessManager() = default;
    ~ProcessManager() { killAll(); }

    void readProcessOutput(pid_t pid, std::function<void(const std::string&)> callback) {
        int fd = -1;
        {
            std::lock_guard<std::mutex> lock(mutex_);
            auto it = processes_.find(pid);
            if (it != processes_.end()) {
                fd = it->second.stdout_fd;
            }
        }

        if (fd == -1) return;

        char buffer[4096];
        std::string line;

        while (true) {
            ssize_t bytes = read(fd, buffer, sizeof(buffer) - 1);
            if (bytes <= 0) break;

            buffer[bytes] = '\0';
            std::string chunk(buffer);

            for (char c : chunk) {
                if (c == '\n') {
                    callback(line);
                    line.clear();
                } else {
                    line += c;
                }
            }
        }

        if (!line.empty()) {
            callback(line);
        }
    }

    void cleanup(ProcessInfo& info) {
        if (info.stdout_fd >= 0) close(info.stdout_fd);
        if (info.stderr_fd >= 0) close(info.stderr_fd);
        info.stdout_fd = -1;
        info.stderr_fd = -1;
    }

    std::map<pid_t, ProcessInfo> processes_;
    std::mutex mutex_;
};

} // namespace rvk
