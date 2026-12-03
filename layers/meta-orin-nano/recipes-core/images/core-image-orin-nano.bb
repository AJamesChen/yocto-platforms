SUMMARY = "Development image for the NVIDIA Jetson Orin Nano devkit"
LICENSE = "MIT"

inherit core-image extrausers

# Development image login. Replace this password before production use.
EXTRA_USERS_PARAMS = "usermod -p '\$6\$OrinNanoDev\$kJDK/twHWR8mAa0dybCrCP/29eL9namBZ2oAgRk7ZxMjQK407rb.D531nP4e.ijaVMNjaCv8NJqUdNygI2IrC/' root;"

# Keep the starting image deliberately small. Add application and hardware
# support packages here as the product requirements become clear.
IMAGE_FEATURES += "ssh-server-openssh"
IMAGE_INSTALL:append = " \
    systemd-networkd-config \
    l4t-usb-device-mode \
    nv-kernel-module-nv-imx219 \
    stereo-camera-viewer \
"
