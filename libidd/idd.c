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
 * No-op replacement for Sony's libidd, the client side of IDD (Sony's
 * usage/crash data collector). Stock blobs link against it to report events: thermal-engine
 * and charge_service on every family, plus the fingerprint HALs (fpc_tac, lib_fpc_tac_shared),
 * secd, libexcal_pal, libsomc_camerapal and libRbsFlow depending on the phone. We ship neither
 * the iddd daemon nor its HAL.
 *
 * Behaviour matches stock libidd with the IDD HAL absent: idd_create()
 * returns NULL, and every call on a NULL handle fails with -1. Only the
 * symbols those blobs import are provided.
 */

#include <stddef.h>

typedef struct idd idd_t;

idd_t* idd_create(void) {
    return NULL;
}

/* Stock takes the address of the handle, frees it and clears it. */
void idd_destroy(idd_t** idd) {
    if (idd) {
        *idd = NULL;
    }
}

int idd_is_active(idd_t* idd) {
    (void)idd;
    return -1;
}

int idd_add_event(idd_t* idd, const char* package, const char* name,
                  const char* payload, size_t size) {
    (void)idd;
    (void)package;
    (void)name;
    (void)payload;
    (void)size;
    return -1;
}

int idd_set_sdata(idd_t* idd, const char* package, const char* name,
                  const char* value) {
    (void)idd;
    (void)package;
    (void)name;
    (void)value;
    return -1;
}
