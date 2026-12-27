// De lokale HTML-server bezit geen API-sleutels en praat alleen met loopback.
const backendPort = document.currentScript.dataset.port
function hkhFetch(path, options) {
  if (!String(path).startsWith('/api/')) throw Error('Onverwacht API-pad')
  return fetch('http://127.0.0.1:' + backendPort + path, options)
}
