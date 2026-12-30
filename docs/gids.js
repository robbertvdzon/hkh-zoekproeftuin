// Bladwijzers uit het onderzoekslogboek blijven werken na de verhuizing.
function openBookmark() {
  const page = document.body.dataset.page
  const hash = location.hash
  if (!hash || document.getElementById(hash.slice(1))) return
  if (['index','zoeken','databases'].includes(page)) {
    location.replace('archief-' + page + '.html' + hash)
  }
}
addEventListener('hashchange', openBookmark)
openBookmark()
