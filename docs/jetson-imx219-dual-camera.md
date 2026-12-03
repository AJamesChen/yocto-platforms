# Dual IMX219 camera on Jetson Orin Nano

The `jetson-orin-nano-devkit` image enables NVIDIA's dual-IMX219 device-tree
overlay:

```text
tegra234-p3767-camera-p3768-imx219-dual.dtbo
```

The overlay is referenced by the generated `/boot/extlinux/extlinux.conf` and
applied by L4TLauncher at boot. The image explicitly installs the BSP's
`nv-kernel-module-nv-imx219` package, which provides `nv_imx219.ko`; no custom
sensor-driver recipe is needed for supported IMX219 modules.

## Hardware

This setup targets the NVIDIA Orin Nano developer-kit carrier board. Connect
the two sensors to its CAM0 and CAM1 CSI connectors using compatible flex cables
for the carrier's 22-position, 0.5 mm connectors. Power off the Jetson before
connecting or removing the cables, and follow the camera module's cable
orientation instructions. The Waveshare IMX219-83 binocular camera is one
example of a dual-sensor module.

The overlay configures both camera interfaces as IMX219 sensors. Stereo vision
applications and sensor synchronization are separate from kernel detection and
are not provided by the kernel driver itself.

## Live preview and calibrated depth

The Orin Nano image includes `stereo-camera-viewer`, a small headless viewer
that captures Argus sensors 0 and 1 and serves the feeds on the wired network.
After booting an image that contains the viewer, open:

```text
http://<jetson-ip>:8080/
```

For example, with the board at `192.168.68.53`, use
`http://192.168.68.53:8080/`. The page shows the left and right feeds, plus a
relative disparity preview until a stereo calibration is loaded. After
calibration, it shows a color-coded depth map in meters. The app requires both
cameras and the NVIDIA Argus daemon.

The same boot-enabled service also publishes RTSP streams on port 8554. Open
one of these URLs in VLC or another RTSP client on the same network:

```text
rtsp://<jetson-ip>:8554/stereo
rtsp://<jetson-ip>:8554/left
rtsp://<jetson-ip>:8554/right
```

`/stereo` is a side-by-side image. Allow TCP port 8554 through the Jetson
firewall if one is enabled. The RTSP endpoints use the same camera capture as
the web preview, so both services do not open the sensors independently.

From a host with FFmpeg installed, verify the stereo endpoint without a
browser:

```sh
ffprobe -v error -rw_timeout 8000000 -rtsp_transport tcp \
  -show_entries stream=codec_name,width,height,avg_frame_rate \
  -of default=noprint_wrappers=1 rtsp://JETSON_IP:8554/stereo
```

For the default capture settings, expect MJPEG at 1280x480 and 15 fps. Use
`ffplay -rtsp_transport tcp rtsp://JETSON_IP:8554/stereo` to view it. `/left`
and `/right` expose the individual 640x480 camera feeds.

Check both services and the RTSP startup message with:

```sh
systemctl status nvargus-daemon stereo-camera-viewer --no-pager
journalctl -u stereo-camera-viewer -b --no-pager
```

To view the page through SSH without exposing port 8080 on the LAN, run this
on the development machine and leave the SSH session open:

```sh
ssh -L 127.0.0.1:8080:127.0.0.1:8080 root@JETSON_IP
```

Then open `http://127.0.0.1:8080/` in the development machine's browser. This
works only after booting the image that contains the `stereo-camera-viewer`
service; an SSH tunnel cannot provide the viewer when the service is absent or
stopped.

## Build, install, and verify a Mender OTA update

Build the Orin Nano image from the `yocto-platforms` repository:

```sh
./scripts/build-orin-nano.sh
```

The Mender artifact is written under
`build/orin-nano/build/tmp/deploy/images/jetson-orin-nano-devkit/`. Transfer it
to `/tmp` on the Jetson; `/data` is a small partition and will not hold the
artifact:

```sh
scp build/orin-nano/build/tmp/deploy/images/jetson-orin-nano-devkit/core-image-orin-nano-jetson-orin-nano-devkit.mender \
  root@JETSON_IP:/tmp/
```

Install and reboot from an SSH session on the Jetson:

```sh
mender-update install /tmp/core-image-orin-nano-jetson-orin-nano-devkit.mender
reboot
```

The install reports that it is installed but uncommitted and requests a reboot.
After the board returns, check that it booted from the other rootfs slot and
that the camera service is healthy:

```sh
findmnt /
nvbootctrl -t rootfs dump-slots-info
systemctl is-active stereo-camera-viewer
journalctl -u stereo-camera-viewer -b -n 30 --no-pager
```

Run the `ffprobe` check above from the host. Commit only after the updated
stream works:

```sh
mender-update commit
mender-update show-artifact
```

If the updated system fails verification, use `mender-update rollback` instead
of committing. The build includes the RTSP GStreamer plugins and the Tegra
Mender verifier integration needed to keep the update pending until commit or
rollback.

## Chessboard calibration

The viewer defaults to a board with 9 inner corners across, 6 down, and
25 mm-wide squares. Use a printed board with those dimensions, or change the
settings in the page to match the board. Measure the printed squares; the
entered size sets the scale of the depth values.

You can use this [9 × 6 inner-corner checkerboard SVG](assets/imx219-stereo-checkerboard.svg).
It has 10 × 7 squares with nominal 25 mm cells. For monitor use, open the SVG
at 100% zoom and measure a cell on the physical screen; enter that measured
size in the viewer because browser and display scaling can change the actual
cell size. Avoid moiré, reflections, and screen glare.

1. Keep the board still and visible in both feeds. Capture at least 12 pairs
   with the board at different distances, tilts, and positions across the
   image. Move the board between captures and avoid glare or motion blur.
2. Select **Calibrate and save**. The viewer estimates each camera's intrinsics,
   the stereo relationship, and rectification maps. It shows the reprojection
   RMS and estimated camera baseline when calibration completes.
3. The calibrated depth map is colored from 0.2 m to 5 m by default. Click a
   pixel in the depth panel to read the median depth of nearby valid pixels.
   Black regions mean the stereo matcher could not find a valid match or the
   depth is outside that range.

The calibration is saved at
`/data/stereo-camera-viewer/calibration.npz` and loaded at service startup. It
is for the viewer's 640x480 capture resolution; recalibrate if that resolution
changes. Use **Clear samples and calibration** before starting over or after
changing the board dimensions.

The calculated scale depends on the measured square size and calibration
quality. Depth can be noisy on low-texture, reflective, or moving objects. The
two CSI streams are not guaranteed to be hardware-synchronized; use a
stationary scene for best results. This is a calibrated stereo depth preview,
not a certified measurement instrument. The web page and calibration controls
have no authentication, so use them only on a trusted development network or
access them through the documented SSH tunnel.

## Verify after boot

Confirm that the overlay is referenced:

```sh
grep -n 'OVERLAYS' /boot/extlinux/extlinux.conf
```

Check driver and sensor detection:

```sh
modinfo nv_imx219
dmesg | grep -iE 'imx219|tegra-capture|nvcsi'
ls -l /dev/video*
```

For CSI cameras, NVIDIA's Argus pipeline is the capture path used by the
viewer. A missing `/dev/video*` glob alone is not enough to diagnose capture;
check the Argus and viewer service status and logs, and try the browser preview.

Both physical cameras must be connected for the dual overlay. If no camera is
detected, check cable compatibility and orientation first, then inspect the
kernel log for I2C or CSI errors.
