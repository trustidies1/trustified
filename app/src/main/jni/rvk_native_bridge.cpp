/**
 * RVK Native Bridge - C++ JNI Implementation
 *
 * Primary bridge between Kotlin frontend and device OS.
 * Handles:
 * - Direct execution of shell commands
 * - Process spawning and management
 * - Memory management
 * - APK compilation engine triggers
 *
 * Part of the dual-backend architecture (C++ + Python)
 * Presented By RVK EDITION
 */

#include <jni.h>
#include <string>
#include <cstdlib>
#include <cstdio>
#include <unistd.h>
#include <sys/wait.h>
#include <sys/stat.h>
#include <signal.h>
#include <map>
#include <mutex>
#include <vector>
#include <android/log.h>

#define LOG_TAG "RVK_NativeBridge"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, LOG_TAG, __VA_ARGS__)

// Process tracking
static std::map<pid_t, int> g_process_pipes;
static std::mutex g_process_mutex;

extern "C" {

/**
 * Execute a shell command and return the output as a string.
 * Uses popen for simple command execution.
 */
JNIEXPORT jstring JNICALL
Java_com_rvkedition_androidstudiomobile_backend_cpp_NativeBridge_nativeExecuteCommand(
    JNIEnv *env,
    jobject /* this */,
    jstring command,
    jstring workingDir
) {
    const char *cmd = env->GetStringUTFChars(command, nullptr);
    const char *dir = env->GetStringUTFChars(workingDir, nullptr);

    LOGI("Executing command: %s in dir: %s", cmd, dir);

    // Build full command with cd
    std::string fullCmd = "cd ";
    fullCmd += dir;
    fullCmd += " && ";
    fullCmd += cmd;
    fullCmd += " 2>&1";

    // Execute using popen
    FILE *pipe = popen(fullCmd.c_str(), "r");
    std::string result;

    if (pipe) {
        char buffer[4096];
        while (fgets(buffer, sizeof(buffer), pipe) != nullptr) {
            result += buffer;
        }
        int status = pclose(pipe);
        if (WIFEXITED(status)) {
            LOGI("Command exited with code: %d", WEXITSTATUS(status));
        }
    } else {
        result = "Error: Failed to execute command";
        LOGE("Failed to popen command: %s", cmd);
    }

    env->ReleaseStringUTFChars(command, cmd);
    env->ReleaseStringUTFChars(workingDir, dir);

    return env->NewStringUTF(result.c_str());
}

/**
 * Spawn a long-running process and return its PID.
 * The process runs in the background with its output piped.
 */
JNIEXPORT jlong JNICALL
Java_com_rvkedition_androidstudiomobile_backend_cpp_NativeBridge_nativeSpawnProcess(
    JNIEnv *env,
    jobject /* this */,
    jstring command,
    jstring workingDir,
    jobjectArray envVars
) {
    const char *cmd = env->GetStringUTFChars(command, nullptr);
    const char *dir = env->GetStringUTFChars(workingDir, nullptr);

    LOGI("Spawning process: %s in dir: %s", cmd, dir);

    // Set up pipe for output
    int pipefd[2];
    if (pipe(pipefd) == -1) {
        LOGE("Failed to create pipe");
        env->ReleaseStringUTFChars(command, cmd);
        env->ReleaseStringUTFChars(workingDir, dir);
        return -1;
    }

    pid_t pid = fork();

    if (pid == -1) {
        LOGE("Failed to fork process");
        close(pipefd[0]);
        close(pipefd[1]);
        env->ReleaseStringUTFChars(command, cmd);
        env->ReleaseStringUTFChars(workingDir, dir);
        return -1;
    }

    if (pid == 0) {
        // Child process
        close(pipefd[0]); // Close read end
        dup2(pipefd[1], STDOUT_FILENO);
        dup2(pipefd[1], STDERR_FILENO);
        close(pipefd[1]);

        // Change working directory
        if (chdir(dir) != 0) {
            perror("chdir failed");
            _exit(1);
        }

        // Set environment variables
        int envCount = env->GetArrayLength(envVars);
        for (int i = 0; i < envCount; i++) {
            jstring envVar = (jstring) env->GetObjectArrayElement(envVars, i);
            const char *envStr = env->GetStringUTFChars(envVar, nullptr);
            putenv(strdup(envStr));
            env->ReleaseStringUTFChars(envVar, envStr);
        }

        // Execute command
        execl("/bin/sh", "sh", "-c", cmd, nullptr);
        _exit(127); // exec failed
    }

    // Parent process
    close(pipefd[1]); // Close write end

    {
        std::lock_guard<std::mutex> lock(g_process_mutex);
        g_process_pipes[pid] = pipefd[0];
    }

    LOGI("Spawned process with PID: %d", pid);

    env->ReleaseStringUTFChars(command, cmd);
    env->ReleaseStringUTFChars(workingDir, dir);

    return static_cast<jlong>(pid);
}

/**
 * Kill a running process by PID.
 */
JNIEXPORT jboolean JNICALL
Java_com_rvkedition_androidstudiomobile_backend_cpp_NativeBridge_nativeKillProcess(
    JNIEnv *env,
    jobject /* this */,
    jlong pid
) {
    pid_t processId = static_cast<pid_t>(pid);
    LOGI("Killing process: %d", processId);

    int result = kill(processId, SIGTERM);
    if (result != 0) {
        // Force kill
        result = kill(processId, SIGKILL);
    }

    // Clean up pipe
    {
        std::lock_guard<std::mutex> lock(g_process_mutex);
        auto it = g_process_pipes.find(processId);
        if (it != g_process_pipes.end()) {
            close(it->second);
            g_process_pipes.erase(it);
        }
    }

    // Wait for process to avoid zombies
    waitpid(processId, nullptr, WNOHANG);

    return result == 0 ? JNI_TRUE : JNI_FALSE;
}

/**
 * Read output from a spawned process.
 */
JNIEXPORT jstring JNICALL
Java_com_rvkedition_androidstudiomobile_backend_cpp_NativeBridge_nativeReadProcessOutput(
    JNIEnv *env,
    jobject /* this */,
    jlong pid
) {
    pid_t processId = static_cast<pid_t>(pid);
    int pipeFd = -1;

    {
        std::lock_guard<std::mutex> lock(g_process_mutex);
        auto it = g_process_pipes.find(processId);
        if (it != g_process_pipes.end()) {
            pipeFd = it->second;
        }
    }

    if (pipeFd == -1) {
        return env->NewStringUTF("");
    }

    std::string output;
    char buffer[4096];

    // Non-blocking read
    fd_set readfds;
    struct timeval timeout;
    timeout.tv_sec = 0;
    timeout.tv_usec = 100000; // 100ms

    FD_ZERO(&readfds);
    FD_SET(pipeFd, &readfds);

    int ready = select(pipeFd + 1, &readfds, nullptr, nullptr, &timeout);
    if (ready > 0) {
        ssize_t bytesRead = read(pipeFd, buffer, sizeof(buffer) - 1);
        if (bytesRead > 0) {
            buffer[bytesRead] = '\0';
            output = buffer;
        }
    }

    return env->NewStringUTF(output.c_str());
}

/**
 * Get the exit code of a completed process.
 */
JNIEXPORT jint JNICALL
Java_com_rvkedition_androidstudiomobile_backend_cpp_NativeBridge_nativeGetProcessExitCode(
    JNIEnv *env,
    jobject /* this */,
    jlong pid
) {
    pid_t processId = static_cast<pid_t>(pid);
    int status;
    pid_t result = waitpid(processId, &status, WNOHANG);

    if (result == processId && WIFEXITED(status)) {
        return WEXITSTATUS(status);
    }
    return -1; // Still running or error
}

/**
 * Check if a process is still alive.
 */
JNIEXPORT jboolean JNICALL
Java_com_rvkedition_androidstudiomobile_backend_cpp_NativeBridge_nativeIsProcessAlive(
    JNIEnv *env,
    jobject /* this */,
    jlong pid
) {
    pid_t processId = static_cast<pid_t>(pid);
    int result = kill(processId, 0); // Signal 0 = check if process exists
    return result == 0 ? JNI_TRUE : JNI_FALSE;
}

/**
 * Set file permissions (chmod).
 */
JNIEXPORT jboolean JNICALL
Java_com_rvkedition_androidstudiomobile_backend_cpp_NativeBridge_nativeChmod(
    JNIEnv *env,
    jobject /* this */,
    jstring path,
    jint mode
) {
    const char *filePath = env->GetStringUTFChars(path, nullptr);
    LOGI("chmod %o %s", mode, filePath);

    int result = chmod(filePath, static_cast<mode_t>(mode));

    env->ReleaseStringUTFChars(path, filePath);
    return result == 0 ? JNI_TRUE : JNI_FALSE;
}

/**
 * Get memory information for the device.
 */
JNIEXPORT jstring JNICALL
Java_com_rvkedition_androidstudiomobile_backend_cpp_NativeBridge_nativeGetMemoryInfo(
    JNIEnv *env,
    jobject /* this */
) {
    FILE *meminfo = fopen("/proc/meminfo", "r");
    std::string result;

    if (meminfo) {
        char line[256];
        while (fgets(line, sizeof(line), meminfo)) {
            result += line;
            // Only read first few lines
            if (result.length() > 500) break;
        }
        fclose(meminfo);
    } else {
        result = "Unable to read memory info";
    }

    return env->NewStringUTF(result.c_str());
}

} // extern "C"
