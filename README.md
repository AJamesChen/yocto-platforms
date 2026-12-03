# yocto-platforms

Reproducible Yocto build configurations and custom layers for embedded Linux
platforms. Raspberry Pi 4 Model B and NVIDIA Jetson Orin Nano are supported;
STM32MP support is planned.

## Raspberry Pi 4B

The Raspberry Pi configuration builds Yocto Project Scarthgap for the
`raspberrypi4-64` machine. The upstream repositories are pinned to the exact
revisions used by the verified base build. The RAUC integration follows the
maintained `scarthgap` branch of `meta-rauc`:

| Repository | Branch | Commit |
| --- | --- | --- |
| Poky | `scarthgap` | `3a3d07f625aee7b87ea1026526b756447c357652` |
| meta-raspberrypi | `scarthgap` | `6ca1f75017cc5d5acdb8bb05634c4bc01fa049fd` |
| meta-rauc | `scarthgap` | `d63878f20eba7a85ecf53566e7a3377e78bb46ac` |
| meta-openembedded | `scarthgap` | `0f00f8b9a21950640da8c5707343e5540133f86e` |

Kas acts as the build manifest and orchestration tool. It checks out the pinned
repositories, generates `local.conf` and `bblayers.conf`, and invokes BitBake.

## Build-host requirements

The Yocto Project recommends at least 90 GB of free disk space and 8 GB of RAM.
A native Linux host is recommended. On Ubuntu or Debian, install the Scarthgap
build dependencies with:

```sh
sudo apt install \
  build-essential chrpath cpio debianutils diffstat file gawk gcc git \
  iputils-ping libacl1 liblz4-tool locales python3 python3-git \
  python3-jinja2 python3-pexpect python3-pip python3-subunit socat texinfo \
  unzip wget xz-utils zstd
sudo locale-gen en_US.UTF-8
```

See the [Yocto Project Scarthgap system requirements][yocto-requirements] for
other supported build-host distributions.

### Install Kas

The Kas project recommends `pipx`, which installs Kas in an isolated Python
environment:

```sh
sudo apt install pipx
pipx ensurepath
pipx install kas
```

If `uv` is already installed, `uv tool install kas` is equivalent.

Confirm that it is on `PATH`:

```sh
kas --version
```

The project has been verified with Kas 5.5. See the [Kas installation
guide][kas-install] for other installation and container options.

## Build

Clone the repository and enter it:

```sh
git clone https://github.com/AJamesChen/yocto-platforms.git
cd yocto-platforms
```

Prepare the source repositories and generated Yocto configuration:

```sh
./scripts/setup-rpi4b.sh
```

Build the default project image:

```sh
./scripts/build-rpi4b.sh
```

The first build downloads and compiles the complete toolchain and target image,
so it can take considerable time. Later builds reuse `downloads` and
`sstate-cache` under `build/rpi4b/`.

The project image extends `core-image-base` with RAUC, U-Boot environment tools,
the kernel in each rootfs, a boot-success service, and an authenticated REST API
for system information and OTA installation. To build only the original
upstream image instead:

```sh
./scripts/build-rpi4b.sh core-image-base
```

Any other BitBake target can be passed as the sole argument:

```sh
./scripts/build-rpi4b.sh core-image-minimal
```

## Build output

Deployable artifacts are written to:

```text
build/rpi4b/build/tmp/deploy/images/raspberrypi4-64/
```

The compressed A/B SD-card image is:

```text
core-image-jamesc-raspberrypi4-64.rootfs.wic.bz2
```

The matching `.wic.bmap` file can be used with `bmaptool` when writing the image
to an SD card.

## Development shell

Start a shell with the generated BitBake environment:

```sh
./scripts/shell-rpi4b.sh
```

Commands such as these can then be run directly:

```sh
bitbake core-image-base
bitbake rpi4-update-bundle
bitbake-layers show-layers
bitbake -e core-image-base
```

Kas can also be used directly if the same work directory is selected:

```sh
export KAS_WORK_DIR="$PWD/build/rpi4b"
kas checkout kas/rpi4b.yml
kas build kas/rpi4b.yml
kas build --target core-image-jamesc kas/rpi4b.yml
kas shell kas/rpi4b.yml
```

## Repository layout

```text
boards/rpi4b/kas.yml                 Raspberry Pi machine and image settings
kas/rpi4b.yml                        Repositories, revisions, and enabled layers
manifests/orin-nano.xml              Jetson repository manifest and revisions
layers/meta-orin-nano/conf/templates/ Jetson build configuration template
layers/meta-jamesc/conf/layer.conf   Custom layer registration
layers/meta-orin-nano/               Jetson product layer and image recipe
layers/meta-jamesc/recipes-core/     Project image recipes
scripts/setup-rpi4b.sh               Checkout and configure the build
scripts/build-rpi4b.sh               Build an image target
scripts/shell-rpi4b.sh               Open the configured BitBake shell
scripts/setup-orin-nano.sh           Checkout and configure the Jetson build
scripts/build-orin-nano.sh           Build the Jetson image target
scripts/shell-orin-nano.sh           Open the configured Jetson BitBake shell
scripts/flash-ota-rpi4b.sh           Upload/install OTA with transfer and RAUC progress
scripts/test-hd44780-rpi4b.sh        Exercise an HD44780 LCD through libgpiod
build/rpi4b/                          Generated sources, caches, and build output
```

Everything below `build/` is generated or downloaded and is intentionally not
tracked by Git.

## Configuration notes

The board configuration enables UART, I2C, SPI, Wi-Fi/Bluetooth firmware,
OpenSSH, Python 3, libgpiod command-line tools, Yocto `debug-tweaks`, and
rootfs-only RAUC A/B updates. After booting the image, verify the interpreter
with `python3 --version` and list GPIO chips with `gpiodetect`. See
[Raspberry Pi 4 A/B OTA with RAUC](docs/ota-rauc.md) for the partition layout,
build and installation procedure, rollback test, and production signing notes.
See [REST API for system information and OTA updates](docs/ota-rest-api.md) for
the authenticated API and bundle-upload workflow.
See [Device web console](docs/device-web.md) for the browser dashboard, default
development login, firmware upload workflow, and service verification.
See [MFRC522 RFID reader](docs/mfrc522.md) for the SPI wiring schematic,
device-tree integration, and UID/MIFARE Classic read-write commands.
See [HD44780 character LCD](docs/hd44780.md) for the verified parallel wiring,
libgpiod test procedure, and GPIO25 sharing restriction.
See [4x4 matrix keypad](docs/keypad-4x4.md) for the eight-wire keypad wiring
and the service that shows key presses on the LCD.
See [ULN2003A stepper motor](docs/uln2003a.md) for pins 32/35/38/40, the
device-tree driver, and direction/speed testing. This configuration disables
the keypad service because those GPIOs are shared with the motor.
See [legacy V4L2 camera](docs/v4l2-legacy-camera.md) for firmware enablement,
driver checks, and a one-frame capture test through `/dev/video0`.

## NVIDIA Jetson Orin Nano

The Orin Nano configuration uses the Android `repo` tool to check out the
Yocto Wrynose LTS (Yocto 6.0.4) from the aligned OpenEmbedded-Core, BitBake,
and `meta-yocto` sources, plus OE4T `meta-tegra`'s `wrynose` branch. That BSP
branch targets Jetson Linux R39.2.1 / JetPack 7.2.1 and supports the Orin Nano
devkit. The source revisions are recorded in the manifest, which also checks
out this project into the workspace. Until this work is merged to `main`, the
Orin Nano manifest and setup script use the `update-mfrc522` branch. The build
configuration is seeded from
`layers/meta-orin-nano/conf/templates/orin-nano` through `TEMPLATECONF`.

The default machine, `jetson-orin-nano-devkit`, targets microSD root storage.
For NVMe root storage, run setup first and change `MACHINE` in
`build/orin-nano/build/conf/local.conf` to
`jetson-orin-nano-devkit-nvme`.

Prepare and build the image:

```sh
./scripts/setup-orin-nano.sh
./scripts/build-orin-nano.sh
```

Install the Android `repo` tool and ensure it is on `PATH` before setup. The
default target is `core-image-orin-nano`; another BitBake target can be passed
as the sole argument. The configured output is a `.tegraflash-tar.zst` package
under `build/orin-nano/build/tmp/deploy/images/<machine>/`. R39 flashing uses
the package's `initrd-flash` script while the devkit is in Force Recovery mode;
see the [`meta-tegra` flashing guide](https://github.com/OE4T/meta-tegra/blob/wrynose/docs/Flashing.md)
for host prerequisites and the complete procedure. Open a configured build
shell with:

```sh
./scripts/shell-orin-nano.sh
```

The starter product layer is `layers/meta-orin-nano`. Its image recipe is
intentionally small and enables OpenSSH plus systemd-networkd DHCP for wired
interfaces named `eth*` or `en*`. Connect the board to a DHCP-enabled network
to get an address for SSH; this image has no desktop. Add application and
board-specific packages there as requirements are established. Its UEFI
extlinux configuration selects 1920x1080 at 60 Hz on `DP-1` so the console
remains readable on a 4K monitor. The image also selects NVIDIA's dual-IMX219
device-tree overlay and includes the `nv_imx219` kernel module for stereo camera
modules connected to both CSI ports. The image also runs a headless web viewer
on port 8080 with left/right streams, chessboard stereo calibration, and a
depth preview in meters. It also publishes RTSP streams on port 8554 for
headless playback from a host. The camera guide covers stream testing and the
Mender OTA install, verification, and commit steps; see the
[dual IMX219 camera guide](docs/jetson-imx219-dual-camera.md). The template enables
root login with the development password `admin`; replace it and review SSH
access before production.

The Orin Nano template also enables Mender's classic A/B update scheme using
the Wrynose `meta-mender`, `meta-mender-community`, and `meta-openembedded`
layers. It emits a `.mender` rootfs update artifact and uses the Tegra-specific
integration to coordinate rootfs slots with NVIDIA's UEFI boot control; Mender's
generic U-Boot integration is disabled because Tegra supplies its own slot
control. The initial
`.tegraflash-tar.zst` image creates the required redundant partition layout;
installing it replaces the existing storage contents. The build does not
flash the board or enroll it with a Mender server. Set `MENDER_SERVER_URL`
before enrollment. Mender requires systemd for its service-based updater.
Validate rollback on the target hardware before production use. See the
upstream [Mender Tegra integration
guide](https://github.com/mendersoftware/meta-mender-community/tree/wrynose/meta-mender-tegra)
for the update scheme details.

For initial SD-card provisioning, extract the matching `.tegraflash-tar.zst`
package into an empty directory. Connect the Orin Nano USB-C OTG port to the
Linux host, enter Force Recovery mode, and run `sudo ./initrd-flash --qspi-only`
from that directory to install the matching QSPI boot firmware. Then connect
the SD card to the host and run `sudo ./dosdcard.sh /dev/sdX`, replacing
`/dev/sdX` with the whole-card device identified with `lsblk` (not a partition
such as `/dev/sdX1`). The SD-card script writes the boot and rootfs partitions,
including `APP` and `APP_b`; it erases the selected card. Disable desktop
automount or unmount any mounted card partitions first. Do not assume the card
device name stays the same after reconnecting it. Wait for `[OK: /dev/sdX]`
before removing the card. The `meta-tegra` [flashing guide](https://github.com/OE4T/meta-tegra/blob/wrynose/docs/Flashing.md)
describes the package and recovery-mode requirements.

The Raspberry Pi Scarthgap configuration uses `debug-tweaks`; the Orin Nano
Wrynose configuration uses `allow-root-login` and the development root password
`admin`. Replace it and review SSH access before producing a production image.

[kas-install]: https://kas.readthedocs.io/en/latest/userguide/getting-started.html
[yocto-requirements]: https://docs.yoctoproject.org/scarthgap/ref-manual/system-requirements.html
