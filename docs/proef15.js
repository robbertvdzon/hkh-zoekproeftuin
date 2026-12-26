const original = new Map(inventaris.rows.filter(([kind]) => kind === 'E')
  .map(([, name, aliases, counts]) => [name, {aliases, count: counts.reduce((a,b) => a+b, 0)}]));
const views = new Map();
const query = document.querySelector('#query');
const choices = document.querySelector('#choices');
const proposal = 'Voorstel';

function addView(title, headings, rows) {
  const button = document.createElement('button');
  button.textContent = title + ' · ' + rows.length;
  button.onclick = () => {
    query.value = '';
    show(title);
  };
  choices.append(button);
  views.set(title, {button, headings, rows: rows.sort((a,b) => a[0].localeCompare(b[0], 'nl'))});
}

function addRow(section, values, tag) {
  const row = section.insertRow();
  for (const value of values) {
    const cell = document.createElement(tag);
    cell.textContent = typeof value === 'number' ? value.toLocaleString('nl-NL') : value;
    row.append(cell);
  }
}

function show(title) {
  const {headings, rows} = views.get(title);
  for (const [label, {button}] of views) button.setAttribute('aria-pressed', String(label === title));
  const body = document.querySelector('#results');
  const head = document.querySelector('#heading');
  head.replaceChildren();
  addRow(head, [...headings, 'Bronnen'], 'th');
  body.replaceChildren();
  const search = query.value.trim().toLowerCase();
  const found = rows.filter(row => row.slice(0, 2).join(' ').toLowerCase().includes(search));
  for (const row of found) addRow(body, row, 'td');
  document.querySelector('#summary').textContent = title + ' · ' + found.length + ' van ' + rows.length;
  query.oninput = () => show(title);
}

addView(proposal, ['Entiteittype', 'Ook zoeken op'], review.types.map(
  ([name, terms, count]) => [name, terms.join(', ') || '—', count]));
for (const action of ['Broncontrole', 'Samenvoegen', 'Verduidelijken', 'Anders vastleggen']) {
  const decisions = Object.entries(review.decisions).filter(([, [kind]]) => kind === action);
  addView(action, ['Oude naam', 'Voorstel', 'Reden'], decisions.map(
    ([name, [, target, reason]]) => [name, target || 'Per bron beoordelen', reason, original.get(name).count]));
}
addView('Zoektermen', ['Oude ingang', 'Losgekoppelde term', 'Reden'],
  Object.entries(review.removed).flatMap(([name, terms]) => terms.map(term => {
    const type = review.types.find(([label, aliases]) =>
      [label, ...aliases].some(word => word.toLowerCase() === term.toLowerCase()));
    const reason = type ? 'Zoek gericht bij ' + type[0] + '.' : 'Deze zoekterm was te specifiek voor de brede ingang.';
    return [name, term, reason, original.get(name).count];
  })));
show(proposal);
