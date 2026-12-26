const {cols, rows} = inventaris;
const collection = document.querySelector('#collection');
const search = document.querySelector('#search');
const buttons = document.querySelectorAll('[data-kind]');
const format = value => value.toLocaleString('nl-NL');
const sum = values => values.reduce((total, value) => total + value, 0);

function appendRow(body, cells) {
  const row = body.insertRow();
  for (const cell of cells) {
    row.insertCell().textContent = typeof cell === 'number' ? format(cell) : cell;
  }
}

function showTypes() {
  const kind = document.querySelector('[aria-pressed="true"]').dataset.kind;
  const index = Number(collection.value);
  const results = document.querySelector('#results');
  results.replaceChildren();
  const matches = [];
  const query = search.value.trim().toLowerCase();
  for (const [category, name, aliases, counts, known, inverse] of rows) {
    if (category !== kind) continue;
    if (![name, ...aliases, ...inverse].some(term => term.toLowerCase().includes(query))) continue;
    const count = index < 0 ? sum(counts) : counts[index];
    if (count) matches.push([name, aliases.join(', ') || '—', known ? 'Startlijst' : 'Voorstel', count, inverse]);
  }
  matches.sort((a, b) => b[3] - a[3] || a[0].localeCompare(b[0], 'nl'));
  for (const match of matches) {
    appendRow(results, match.slice(0, 4));
    if (match[4].length) {
      const note = document.createElement('span');
      note.textContent = 'Omgekeerd · ' + match[4].join(', ');
      results.lastElementChild.cells[1].append(note);
    }
  }
  const proposals = matches.filter(row => row[2] === 'Voorstel').length;
  document.querySelector('#summary').textContent = `${matches.length} typen · ${proposals} nieuwe voorstellen`;
}

for (const [index, column] of cols.entries()) {
  appendRow(document.querySelector('#coverage'), column);
  if (column[5]) collection.add(new Option(column[0], index));
}
const reviewed = sum(cols.map(column => column[5]));
const total = sum(cols.map(column => column[1]));
document.querySelector('#progress').textContent =
  `${format(reviewed)} van ${format(total)} records bekeken · ${rows.length} verschillende typen`;
const singletons = rows.filter(row => sum(row[3]) === 1).length;
const linked = sum(cols.map(column => column[6]));
document.querySelector('#spread').textContent =
  `Bij ${format(linked)} records is minstens één type genoteerd. ${singletons} typen zijn elk in één record genoteerd. Die bespreken we eerst. Een zeldzaam type kan juist nuttig zijn voor een gerichte zoekvraag.`;
for (const button of buttons) {
  button.onclick = () => {
    search.value = '';
    for (const tab of buttons) tab.setAttribute('aria-pressed', String(tab === button));
    showTypes();
  };
}
collection.onchange = showTypes;
search.oninput = showTypes;
showTypes();
