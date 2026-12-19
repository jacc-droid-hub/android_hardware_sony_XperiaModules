# XperiaModules: Sony code shared by the yoshino, nile, tama and edo trees.
#
# In the platform's BoardConfig:
#   BOARD_SEPOLICY_DIRS (or BOARD_VENDOR_SEPOLICY_DIRS) += hardware/sony/XperiaModules/sepolicy/vendor
#   BOARD_PLAT_PRIVATE_SEPOLICY_DIR += hardware/sony/XperiaModules/sepolicy/private
# In the platform's product makefile:
#   $(call inherit-product, hardware/sony/XperiaModules/xperiamodules.mk)
# and import the namespace in the platform's soong_namespace (libsony_variant for its libinit).
#
# XperiaParts settings: declare what the device has (anything not declared is hidden):
#   ro.vendor.xperiaparts.glove.node=<sysfs node>     [.on=<value> .off=<value>, default 1/0]
#   ro.vendor.xperiaparts.stamina.node=<sysfs node>   [.on=<value> .off=<value>, default 1/0]
#   ro.vendor.xperiaparts.ultradim.node=<backlight full-scale current node>
#   vendor.ultra_dim.default=<normal value>  vendor.ultra_dim.low=<dimmed value>
# XperiaParts sets persist.sys.touch.glove_mode and sys.xperiaparts.{stamina,ultradim}, and
# init.xperiaparts.rc writes them to the nodes.
# Devices whose modem uses Sony's *_tar.mbn configs (yoshino, nile) also inherit
# hardware/sony/XperiaModules/CustomizationSelector/customizationselector.mk for the modem switcher.

PRODUCT_PACKAGES += \
    XperiaParts \
    init.xperiaparts.rc

# libsony_variant (init/), libidd (libidd/)
PRODUCT_SOONG_NAMESPACES += \
    hardware/sony/XperiaModules

# Call-recording overlay
DEVICE_PACKAGE_OVERLAYS += \
    hardware/sony/XperiaModules/overlay-lineage

# No-op libidd for blobs that link Sony's IDD client; RemovePackages drops AOSP Camera2
# (Sony's camera is the camera app)
PRODUCT_PACKAGES += \
    libidd \
    RemovePackages

# TimeKeep keeps the clock across reboots from the read-only RTC, in place of Qualcomm's
# time_daemon; libtime_genoff answers the blobs that asked time_daemon for the time
PRODUCT_PACKAGES += \
    libtime_genoff \
    timekeep \
    TimeKeep

# CyanogenMod-era apps (vendor/classic): the 4.4 CM File Manager and the old live
# wallpapers, Phase Beam included
$(call inherit-product-if-exists, vendor/classic/config.mk)
