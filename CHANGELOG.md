## 1.1.0

- Update Android to the published HaishinKit.kt 0.21.1 release instead of a development snapshot.
- Migrate Android RTC/WebSocket integration to the native `Rtc*` API names.
- Raise the Swift HaishinKit dependency minimum from 2.3.0 to 2.3.1.
- Align Android CI and Dokka with the published dependency, and add the project landing page.
- Document release-tag installation for SwiftPM and JitPack.

### Android migration

`RealtimeSession.outgoing` and `incoming` now return `com.haishinkit.rtc.RtcStream`.
Update explicit `RTCStream` type references/imports and rebuild Android consumers.
The conversation lifecycle API is unchanged.
