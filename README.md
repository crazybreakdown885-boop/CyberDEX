# cyberDEX 🐧

Android-to-Android screen mirroring prototype. The current development milestone adds a real Wi-Fi H.264 capture/transport/decoder path.

## Wi-Fi alpha (0.2.0)

1. Connect both Android devices to the same Wi-Fi network.
2. On the receiver, tap **Receber transmissão** and keep the screen open. It displays the receiver's local IPv4 address and listens on TCP port 5000.
3. On the sender, tap **Transmitir tela**, approve Android's screen-capture prompt, enter the receiver IP, and keep the app's foreground notification active.
4. Stop by tapping **Parar receptor** on the receiver and stopping the sender service.

The stream uses Android MediaProjection + MediaCodec H.264 hardware encoding and decoding where available, over a local TCP connection. Resolution is capped at 1280 pixels wide and the initial target is 30 FPS / 2 Mbps. This is an alpha implementation, not a claim of zero latency or universal codec support.

## Not implemented yet

- Pairing authentication and AES-GCM transport encryption.
- Adaptive bitrate/FPS and robust reconnection.
- USB data transport. USB host/device roles and hardware support vary; a cable alone does not create a video input.
- Audio capture.
- Device-to-device testing across the full Android 5+ range.

## Compatibility

Minimum SDK is Android 5.0 (API 21). MediaProjection and hardware codecs vary by Android version and device. A device without a compatible AVC encoder/decoder may fail to stream.

## Build

JDK 17, Android Gradle Plugin 8.6.1, Gradle 8.7.
