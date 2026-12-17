LOCAL_PATH := $(call my-dir)

# Only for the Sony device trees
ifneq ($(filter device/sony/%,$(TARGET_DEVICE_DIR)),)

include $(CLEAR_VARS)
LOCAL_MODULE := init.xperiaparts.rc
LOCAL_MODULE_CLASS := ETC
LOCAL_MODULE_TAGS := optional
LOCAL_SRC_FILES := init/init.xperiaparts.rc
LOCAL_MODULE_RELATIVE_PATH := init
LOCAL_VENDOR_MODULE := true
include $(BUILD_PREBUILT)

include $(call all-makefiles-under,$(LOCAL_PATH))

endif
