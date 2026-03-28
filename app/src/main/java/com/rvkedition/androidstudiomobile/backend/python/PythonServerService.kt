package com.rvkedition.androidstudiomobile.backend.python

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.rvkedition.androidstudiomobile.R
import com.rvkedition.androidstudiomobile.RvkApplication
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

/**
 * Python Backend Service - Runs a lightweight local HTTP/WebSocket server
 * on the device for:
 * - Real-time Gradle syncing
 * - Live dependency resolution
 * - Build log parsing and streaming to UI
 * - Background daemon for non-blocking operations
 */
class PythonServerService : Service() {

    private var serverProcess: Process? = null
    private var isRunning = false

    companion object {
        const val CHANNEL_ID = "rvk_python_server"
        const val NOTIFICATION_ID = 1001
        const val SERVER_PORT = 8765
        const val HTTP_PORT = 8766

        var serverCallback: ((String) -> Unit)? = null
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, createNotification())
        startPythonServer()
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        stopPythonServer()
    }

    private fun startPythonServer() {
        if (isRunning) return

        Thread {
            try {
                val pythonDir = RvkApplication.getPythonDir()
                val pythonBin = "$pythonDir/bin/python3"
                val serverScript = "${RvkApplication.getInternalFilesDir()}/python_server.py"

                // Write the server script
                writePythonServerScript(serverScript)

                // Make python executable
                File(pythonBin).let { file ->
                    if (file.exists()) file.setExecutable(true)
                }

                val processBuilder = ProcessBuilder(pythonBin, serverScript)
                    .directory(File(RvkApplication.getInternalFilesDir()))
                    .redirectErrorStream(true)

                val env = processBuilder.environment()
                env["PYTHONPATH"] = "$pythonDir/lib"
                env["HOME"] = RvkApplication.getInternalFilesDir()
                env["JAVA_HOME"] = RvkApplication.getJdkDir()
                env["ANDROID_HOME"] = RvkApplication.getSdkDir()

                serverProcess = processBuilder.start()
                isRunning = true

                val reader = BufferedReader(InputStreamReader(serverProcess!!.inputStream))
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    serverCallback?.invoke(line!!)
                }
            } catch (e: Exception) {
                serverCallback?.invoke("Python server error: ${e.message}")
                isRunning = false
            }
        }.start()
    }

    private fun stopPythonServer() {
        serverProcess?.destroyForcibly()
        serverProcess = null
        isRunning = false
    }

    private fun writePythonServerScript(path: String) {
        val script = """
import asyncio
import json
import os
import subprocess
import sys

try:
    import websockets
except ImportError:
    # Fallback: use simple socket server
    import socket
    import threading

    class SimpleWSServer:
        def __init__(self, host='127.0.0.1', port=$SERVER_PORT):
            self.host = host
            self.port = port
            self.clients = []
            self.server = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
            self.server.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)

        def start(self):
            self.server.bind((self.host, self.port))
            self.server.listen(5)
            print(f"Simple server listening on {self.host}:{self.port}")
            while True:
                client, addr = self.server.accept()
                threading.Thread(target=self.handle_client, args=(client,)).start()

        def handle_client(self, client):
            self.clients.append(client)
            try:
                while True:
                    data = client.recv(4096)
                    if not data:
                        break
                    msg = json.loads(data.decode('utf-8'))
                    response = self.process_message(msg)
                    client.send(json.dumps(response).encode('utf-8'))
            except Exception as e:
                print(f"Client error: {e}")
            finally:
                self.clients.remove(client)
                client.close()

        def process_message(self, msg):
            action = msg.get('action', '')
            if action == 'gradle_sync':
                return self.gradle_sync(msg)
            elif action == 'resolve_deps':
                return self.resolve_dependencies(msg)
            elif action == 'build':
                return self.run_build(msg)
            elif action == 'parse_log':
                return self.parse_build_log(msg)
            return {'status': 'unknown_action'}

        def gradle_sync(self, msg):
            project_path = msg.get('project_path', '')
            java_home = os.environ.get('JAVA_HOME', '')
            cmd = f'sh gradlew dependencies'
            try:
                result = subprocess.run(
                    ['sh', '-c', cmd],
                    cwd=project_path,
                    capture_output=True,
                    text=True,
                    env={**os.environ, 'JAVA_HOME': java_home},
                    timeout=120
                )
                return {
                    'status': 'success' if result.returncode == 0 else 'error',
                    'output': result.stdout,
                    'errors': result.stderr
                }
            except Exception as e:
                return {'status': 'error', 'message': str(e)}

        def resolve_dependencies(self, msg):
            build_file = msg.get('build_file', '')
            try:
                with open(build_file, 'r') as f:
                    content = f.read()
                deps = []
                for line in content.split('\n'):
                    line = line.strip()
                    if 'implementation(' in line or 'implementation "' in line:
                        dep = line.split('"')[1] if '"' in line else ''
                        if dep:
                            deps.append(dep)
                return {'status': 'success', 'dependencies': deps}
            except Exception as e:
                return {'status': 'error', 'message': str(e)}

        def run_build(self, msg):
            project_path = msg.get('project_path', '')
            task = msg.get('task', 'assembleDebug')
            java_home = os.environ.get('JAVA_HOME', '')
            cmd = f'sh gradlew {task}'
            try:
                process = subprocess.Popen(
                    ['sh', '-c', cmd],
                    cwd=project_path,
                    stdout=subprocess.PIPE,
                    stderr=subprocess.STDOUT,
                    text=True,
                    env={**os.environ, 'JAVA_HOME': java_home}
                )
                output_lines = []
                for line in iter(process.stdout.readline, ''):
                    output_lines.append(line.strip())
                    for client in self.clients:
                        try:
                            client.send(json.dumps({
                                'type': 'build_output',
                                'line': line.strip()
                            }).encode('utf-8'))
                        except:
                            pass
                process.wait()
                return {
                    'status': 'success' if process.returncode == 0 else 'error',
                    'exit_code': process.returncode,
                    'output': output_lines
                }
            except Exception as e:
                return {'status': 'error', 'message': str(e)}

        def parse_build_log(self, msg):
            log_text = msg.get('log', '')
            errors = []
            warnings = []
            for line in log_text.split('\n'):
                if 'error:' in line.lower() or 'e:' in line:
                    errors.append(line.strip())
                elif 'warning:' in line.lower() or 'w:' in line:
                    warnings.append(line.strip())
            return {
                'status': 'success',
                'errors': errors,
                'warnings': warnings,
                'error_count': len(errors),
                'warning_count': len(warnings)
            }

    server = SimpleWSServer()
    server.start()
    sys.exit(0)

# WebSocket version (used when websockets is available)
CONNECTED_CLIENTS = set()

async def handle_client(websocket, path=None):
    CONNECTED_CLIENTS.add(websocket)
    try:
        async for message in websocket:
            data = json.loads(message)
            action = data.get('action', '')

            if action == 'gradle_sync':
                response = await gradle_sync(data)
            elif action == 'resolve_deps':
                response = await resolve_dependencies(data)
            elif action == 'build':
                response = await run_build(data, websocket)
            elif action == 'parse_log':
                response = parse_build_log(data)
            else:
                response = {'status': 'unknown_action'}

            await websocket.send(json.dumps(response))
    except Exception as e:
        print(f"WebSocket error: {e}")
    finally:
        CONNECTED_CLIENTS.discard(websocket)

async def gradle_sync(data):
    project_path = data.get('project_path', '')
    java_home = os.environ.get('JAVA_HOME', '')
    cmd = 'sh gradlew dependencies'
    proc = await asyncio.create_subprocess_shell(
        cmd, cwd=project_path,
        stdout=asyncio.subprocess.PIPE,
        stderr=asyncio.subprocess.PIPE,
        env={**os.environ, 'JAVA_HOME': java_home}
    )
    stdout, stderr = await asyncio.wait_for(proc.communicate(), timeout=120)
    return {
        'status': 'success' if proc.returncode == 0 else 'error',
        'output': stdout.decode(),
        'errors': stderr.decode()
    }

async def resolve_dependencies(data):
    build_file = data.get('build_file', '')
    try:
        with open(build_file, 'r') as f:
            content = f.read()
        deps = []
        for line in content.split('\n'):
            line = line.strip()
            if 'implementation(' in line or 'implementation "' in line:
                dep = line.split('"')[1] if '"' in line else ''
                if dep:
                    deps.append(dep)
        return {'status': 'success', 'dependencies': deps}
    except Exception as e:
        return {'status': 'error', 'message': str(e)}

async def run_build(data, websocket):
    project_path = data.get('project_path', '')
    task = data.get('task', 'assembleDebug')
    java_home = os.environ.get('JAVA_HOME', '')
    cmd = f'sh gradlew {task}'

    proc = await asyncio.create_subprocess_shell(
        cmd, cwd=project_path,
        stdout=asyncio.subprocess.PIPE,
        stderr=asyncio.subprocess.STDOUT,
        env={**os.environ, 'JAVA_HOME': java_home}
    )

    output_lines = []
    while True:
        line = await proc.stdout.readline()
        if not line:
            break
        decoded = line.decode().strip()
        output_lines.append(decoded)
        await websocket.send(json.dumps({
            'type': 'build_output',
            'line': decoded
        }))

    await proc.wait()
    return {
        'status': 'success' if proc.returncode == 0 else 'error',
        'exit_code': proc.returncode,
        'output': output_lines
    }

def parse_build_log(data):
    log_text = data.get('log', '')
    errors = []
    warnings = []
    for line in log_text.split('\n'):
        if 'error:' in line.lower() or 'e:' in line:
            errors.append(line.strip())
        elif 'warning:' in line.lower() or 'w:' in line:
            warnings.append(line.strip())
    return {
        'status': 'success',
        'errors': errors,
        'warnings': warnings,
        'error_count': len(errors),
        'warning_count': len(warnings)
    }

async def main():
    print(f"WebSocket server starting on 127.0.0.1:$SERVER_PORT")
    async with websockets.serve(handle_client, "127.0.0.1", $SERVER_PORT):
        print(f"WebSocket server running on ws://127.0.0.1:$SERVER_PORT")
        await asyncio.Future()

if __name__ == '__main__':
    asyncio.run(main())
""".trimIndent()

        File(path).writeText(script)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "RVK Python Server",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background Python server for build sync"
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Android Studio Mobile")
            .setContentText("Build server running")
            .setSmallIcon(R.drawable.ic_logo)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
}
