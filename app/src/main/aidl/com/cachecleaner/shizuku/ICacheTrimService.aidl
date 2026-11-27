package com.cachecleaner.shizuku;

interface ICacheTrimService {
    // Reserved transaction code Shizuku uses to stop a user service.
    void destroy() = 16777114;

    // Returns the exit code of `pm trim-caches`.
    int trimCaches() = 1;
}
