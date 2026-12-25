// Exporteer dezelfde drie platte lijsten als op de beoordelingspagina.
const { readFileSync } = require('node:fs')
const { runInNewContext } = require('node:vm')
const files = ['startlijst', 'gebeurtenissen', 'relaties', 'keuzes']
const scripts = files.map(file => readFileSync('docs/' + file + '.js', 'utf8'))
const { candidates, variants } = runInNewContext(scripts.join('\n') + '\n;({ candidates, variants })')
for (const [kind, types] of Object.entries(candidates)) {
    for (const type of types) {
        const aliases = [...type.terms || [], ...variants[kind][type.name] || []]
        console.log(JSON.stringify({ kind, name: type.name, definition: type.meaning, aliases,
            direction: type.direction, inverse: type.reverse || [] }))
    }
}
