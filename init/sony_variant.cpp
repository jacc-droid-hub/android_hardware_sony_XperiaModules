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

// Shared by the Sony platforms (yoshino, nile, tama, edo): each family's libinit links it whole.
//
// Sony's LTALabel partition (mounted read-only at /lta-label in first stage) holds the phone's
// e-label pages. One of them names the exact variant: "Model: H3123" in pages/menu.htm on older
// phones, "MODEL: XQ-AS62" in the root elabel-*.html on edo. Some carrier variants (docomo/au)
// have no model line at all; then nothing is changed.

#include "sony_variant.h"

#include <cctype>
#include <cstring>
#include <dirent.h>
#include <fstream>
#include <iterator>
#include <string>
#include <vector>

#define _REALLY_INCLUDE_SYS__SYSTEM_PROPERTIES_H_
#include <sys/_system_properties.h>

namespace {

constexpr auto kLtaLabelDir = "/lta-label";

// Same sources as build/tools/releasetools (with "" for the plain ro.product.* props).
const std::vector<std::string> kProductPropSources = {
    "", "product.", "product_services.", "odm.", "vendor.", "system.",
};

std::string read_file(const std::string& path) {
    std::ifstream file(path, std::ios::binary);
    return std::string(std::istreambuf_iterator<char>(file), std::istreambuf_iterator<char>());
}

// Returns the token after the first "model:" (any case), e.g. "H3123" or "XQ-AS62".
std::string find_model(const std::string& text) {
    std::string lower(text);
    for (auto& c : lower) c = tolower(static_cast<unsigned char>(c));

    for (size_t pos = lower.find("model:"); pos != std::string::npos;
         pos = lower.find("model:", pos + 1)) {
        size_t start = pos + strlen("model:");
        while (start < text.size() && isspace(static_cast<unsigned char>(text[start]))) start++;
        size_t end = start;
        while (end < text.size() &&
               (isalnum(static_cast<unsigned char>(text[end])) || text[end] == '-')) {
            end++;
        }
        if (end - start >= 4) {
            std::string model = text.substr(start, end - start);
            for (auto& c : model) c = toupper(static_cast<unsigned char>(c));
            return model;
        }
    }
    return "";
}

std::string get_prop(const std::string& name) {
    std::string value;
    if (auto pi = __system_property_find(name.c_str())) {
        __system_property_read_callback(
                pi,
                [](void* cookie, const char*, const char* v, unsigned) {
                    *static_cast<std::string*>(cookie) = v;
                },
                &value);
    }
    return value;
}

void set_prop(const std::string& name, const std::string& value, bool add) {
    if (auto pi = (prop_info*)__system_property_find(name.c_str())) {
        __system_property_update(pi, value.c_str(), value.size());
    } else if (add) {
        __system_property_add(name.c_str(), name.size(), value.c_str(), value.size());
    }
}

}  // namespace

std::string sony_read_variant() {
    std::vector<std::string> files;
    if (DIR* dir = opendir(kLtaLabelDir)) {
        while (dirent* entry = readdir(dir)) {
            std::string name = entry->d_name;
            if (name.size() > 5 && name.compare(name.size() - 5, 5, ".html") == 0) {
                files.push_back(std::string(kLtaLabelDir) + "/" + name);
            }
        }
        closedir(dir);
    }
    files.push_back(std::string(kLtaLabelDir) + "/pages/menu.htm");

    for (const auto& path : files) {
        std::string model = find_model(read_file(path));
        if (!model.empty()) return model;
    }
    return "";
}

void sony_load_variant_properties() {
    std::string variant = sony_read_variant();
    if (variant.empty()) return;

    // For anything that needs the exact variant later (Settings, XperiaParts, init scripts).
    set_prop("ro.sony.variant", variant, true);

    // "Xperia XA2" -> "Xperia XA2 (H3123)", in every ro.product.*model the build set.
    std::string name;
    for (const auto& source : kProductPropSources) {
        name = get_prop("ro.product." + source + "model");
        if (!name.empty()) break;
    }
    if (name.empty() || name == variant) {
        name = variant;
    } else {
        name += " (" + variant + ")";
    }
    for (const auto& source : kProductPropSources) {
        set_prop("ro.product." + source + "model", name, false);
    }
}

void sony_set_variant_device_name() {
    std::string variant = sony_read_variant();
    if (variant.empty()) return;

    // Only props the build already set: these are what a stock fingerprint has (e.g. H8314).
    for (const auto& source : kProductPropSources) {
        set_prop("ro.product." + source + "device", variant, false);
        set_prop("ro.product." + source + "name", variant, false);
    }
}
