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

#pragma once

#include <string>

// The exact variant from /lta-label (e.g. "H8314", "XQ-AS62"), or "" if the label names none.
std::string sony_read_variant();

// Call from vendor_load_properties(): sets ro.sony.variant and appends the variant to the
// marketing name in ro.product.*model ("Xperia XZ2 Compact (H8314)"). No-op without a variant.
void sony_load_variant_properties();

// For devices whose build uses a stock fingerprint: ro.product.*device and *name become the
// variant, so an H8314 doesn't claim to be the H8324 the fingerprint came from.
void sony_set_variant_device_name();
