package com.example.shizuku;

interface IShizukuBoostService {
    boolean forceStopPackage(String packageName);
    void destroy();
}
