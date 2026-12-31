package com.deepwechat.app;

interface IDeepShell {
    String exec(String cmd, int timeoutMs);
    String info();
}
