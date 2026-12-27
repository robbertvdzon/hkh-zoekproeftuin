// De tabelviewer en de werkbank gebruiken dezelfde FK's uit de PostgreSQL-catalogus.
const records = (() => {
  const cache = new Map()
  async function page(table, keys = {}, page = 1, size = 10) {
    const params = new URLSearchParams({table: table.name, page, size, ...keys})
    const response = await hkhFetch('/api/inspection/data/rows?' + params)
    if (!response.ok) throw Error('Kan ' + table.name + ' niet openen')
    const {rows, total} = await response.json()
    return {total, rows: rows.map(values => Object.fromEntries(table.columns.map((key,i) => [key, values[i]])))}
  }
  function remember(table, row) {
    const title = row.name || row.label || row.title || row.description || row.model || row.content ||
      (row.collection && row.collection + ' ' + row.number) || row.role || row.summary || row.term || table
    cache.set(table + '/' + row.id, Promise.resolve(title))
    return title
  }
  async function label(anchor, tables, table, id) {
    const key = table + '/' + id
    if (!cache.has(key)) {
      const parent = tables.find(t => t.name === table)
      if (!parent) return
      cache.set(key, page(parent, {id}).then(p => p.rows[0] && remember(table, p.rows[0])))
    }
    try {
      const title = await cache.get(key)
      if (title) {
        anchor.title = title
        anchor.textContent = id + ' (' + title.slice(0,70) + (title.length > 70 ? '…' : '') + ')'
      }
    } catch { cache.delete(key) }
  }
  return {page, label, remember, clear: () => cache.clear()}
})()
