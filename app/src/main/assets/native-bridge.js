/* HALEO STUDIO — native-bridge.js (assets/native-bridge.js) */
(function (w) {
  const native = w.HaleoSDK || null;
  const api = {
    version: "1.0.0",
    packageName: "com.haleo.myapp",
    isNative: () => Boolean(native),
    vibrate: (ms = 40) => native && native.vibrate ? native.vibrate(ms) : (navigator.vibrate && navigator.vibrate(ms)),
    isBiometricAvailable: () => native && native.isBiometricAvailable ? native.isBiometricAvailable() : false,
    authenticateBiometric: (cbId, title, subtitle) => {
      if (native && native.authenticateBiometric) return native.authenticateBiometric(cbId, title, subtitle);
      if (typeof w[cbId] === "function") w[cbId](false);
    },
    composeSms: (phone, msg) => native && native.composeSms ? native.composeSms(phone, msg) : (w.location.href = "sms:" + phone + "?body=" + encodeURIComponent(msg || "")),
    startBackgroundService: () => native && native.startBackgroundService && native.startBackgroundService(),
    setAppIcon: (aliasName) => native && native.setAppIcon && native.setAppIcon(aliasName)
  };
  w.HaleoSDK = api;
  w.WebToApk = api; // Alias tương thích ngược
})(window);