# XperiaModules

Sony code shared by the yoshino, nile, tama and edo trees on LineageOS 17.1 / RR-Q. Synced to
`hardware/sony/XperiaModules`. Formerly XperiaParts; it also holds what used to be
`device/sony/common` (history kept).

* `XperiaParts/`: the settings app: glove mode, touch stamina, the Ultra Dim quick settings tile,
  and the front end for CustomizationSelector.
* `CustomizationSelector/`: OpenCustomizationSelector, the open modem switcher for devices whose
  modem loads Sony's `*_tar.mbn` configs. When no config matches the SIM it falls back to the
  generic IR.51/IR.92 (VoLTE) profile.
* `init/init.xperiaparts.rc` and `sepolicy/vendor/`: apply the settings to the device's sysfs nodes.
* `init/sony_variant.*`: `libsony_variant`, the model/variant detection each platform's libinit uses.
* `libidd/`: a no-op `libidd` for blobs that link Sony's IDD client.
* `overlay-lineage/`: the Dialer call-recording overlay.
* `remove_packages/`: `RemovePackages` (drops AOSP Camera2).

See `xperiamodules.mk` for how a platform enables it and how devices declare their nodes.

Both apps came from `android_device_sony_yoshino-common` (`hardware/XperiaParts`,
`hardware/OpenCustomizationSelector`) by Shashank Verma (shank03) and Alexander Grund
(Flamefire); their history is kept.
