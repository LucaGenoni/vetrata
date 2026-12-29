// Classic script on purpose: it has to run where the modules do not.
(function () {
  function tooOld() {
    document.getElementById("old").hidden = false;
    document.getElementById("app").hidden = true;
  }
  window.addEventListener("error", function () {
    if (!window.vetrataReady) tooOld();
  });
  // WebRTC and cryptography are missing on http too: who needs them says it.
  document.addEventListener("DOMContentLoaded", function () {
    var ok = "noModule" in document.createElement("script") && window.crypto && window.WebSocket
      && window.HTMLDialogElement && Element.prototype.replaceChildren;
    if (!ok) tooOld();
  });
})();
