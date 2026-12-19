/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

/*
 * Qualcomm's libtime_genoff passes each request to time_daemon, which keeps a time offset per
 * "time base" (RTC, user, modem, DRM, ...). These trees run TimeKeep instead of time_daemon, so the
 * system clock (set by TimeKeep at boot, then by network time) is the single source of time:
 *   - get, in milliseconds or seconds, for any base: the system clock;
 *   - set, for any base: accepted and ignored (Android sets the system clock itself);
 *   - the Julian (calendar struct) unit is refused, as its layout isn't known here.
 * The RIL (libril-qc-*), IMS (lib-imsdpl), DRM (libdrmtime) and cnss_diag blobs only import
 * time_genoff_operation. Request layout checked against the stock library: base at 0, value
 * pointer at 8, unit at 16, operation at 20 (arm64); 0 on success, -EINVAL otherwise.
 */

#define LOG_TAG "QC-time-services"

#include <errno.h>
#include <stdint.h>
#include <time.h>

#include <log/log.h>

typedef enum {
    TIME_STAMP = 0,
    TIME_MSEC,
    TIME_SECS,
    TIME_JULIAN,
} time_unit_type;

typedef enum {
    T_SET = 0,
    T_GET,
} time_genoff_opr_type;

typedef struct {
    int base;
    void* ts_val;
    int unit;
    int operation;
} time_genoff_info_type;

#define ATS_MAX 16 /* highest base the stock library takes */

int time_genoff_operation(time_genoff_info_type* pargs) {
    struct timespec ts;
    uint64_t msec;

    if (!pargs || !pargs->ts_val || pargs->base < 0 || pargs->base > ATS_MAX) {
        return -EINVAL;
    }
    if (pargs->unit != TIME_MSEC && pargs->unit != TIME_SECS) {
        ALOGW("base %d: unit %d not supported", pargs->base, pargs->unit);
        return -EINVAL;
    }

    switch (pargs->operation) {
        case T_GET:
            if (clock_gettime(CLOCK_REALTIME, &ts)) {
                return -EINVAL;
            }
            msec = (uint64_t)ts.tv_sec * 1000 + ts.tv_nsec / 1000000;
            *(uint64_t*)pargs->ts_val = pargs->unit == TIME_MSEC ? msec : msec / 1000;
            return 0;
        case T_SET:
            ALOGV("base %d: set %llu ignored", pargs->base,
                  (unsigned long long)*(uint64_t*)pargs->ts_val);
            return 0;
        default:
            return -EINVAL;
    }
}
