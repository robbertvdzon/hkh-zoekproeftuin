// Uit ARCHITECTUUR.md, tabel 2. Alle strategieën gebruiken dezelfde toetsset.
const resultaten = [
  ['Vector (HNSW)', 0.61, 0.66, 0.78, 46, 53],
  ['Hybride + fuzzy', 0.60, 0.62, 0.67, 1280, 2485],
  ['Hybride + selectieve fuzzy', 0.55, 0.56, 0.60, 326, 1122],
  ['Selectief + relatienetwerk', 0.55, 0.55, 0.58, 289, 952],
  ['Volledige tekst', 0.34, 0.29, 0.22, 150, 385]
];
const toelichting = [
  'Welk deel van de verwachte bronnen staat gemiddeld bij de eerste tien treffers? Hoger is beter.',
  'Hoe hoog staan relevante bronnen in de top tien? Een score van 1 is de ideale volgorde.',
  'Bij welk deel van de vragen is de eerste treffer een verwachte bron? Hoger is beter.',
  'Gemiddelde zoektijd zonder het schrijven van het antwoord. Korter is sneller.',
  'Bij 95% van de zoekopdrachten duurde het zoeken hooguit zo lang. Korter is sneller.'
];
const keuze = document.querySelector('#maat');
const grafiek = document.querySelector('#grafiek');
function teken() {
  const kolom = keuze.selectedIndex + 1;
  const tijd = kolom >= 4;
  const maximum = tijd ? Math.max(...resultaten.map(rij => rij[kolom])) : 1;
  document.querySelector('#uitleg').textContent = toelichting[kolom - 1];
  grafiek.replaceChildren();
  for (const rij of resultaten) {
    const waarde = rij[kolom];
    const regel = document.createElement('div');
    regel.className = 'result';
    const getal = document.createElement('strong');
    getal.textContent = tijd ? waarde.toLocaleString('nl-NL') + ' ms'
      : kolom === 2 ? waarde.toFixed(2).replace('.', ',') : Math.round(waarde * 100) + '%';
    const spoor = document.createElement('div');
    spoor.className = 'track';
    const balk = document.createElement('span');
    balk.style.width = (waarde / maximum * 100) + '%';
    spoor.append(balk);
    regel.append(rij[0], getal, spoor);
    grafiek.append(regel);
  }
}
keuze.addEventListener('change', teken);
teken();

// Volg het hoofdstuk dat net onder de navigatie in beeld staat.
const links = [...document.querySelectorAll('nav a')];
function markeerHoofdstuk() {
  const grens = document.querySelector('nav').offsetHeight + 50;
  const actief = links.findLast(link => document.querySelector(link.hash).getBoundingClientRect().top <= grens);
  const onderaan = window.innerHeight + window.scrollY >= document.body.scrollHeight - 1;
  for (const link of links) {
    if (link === (onderaan ? links.at(-1) : actief)) link.setAttribute('aria-current', 'location');
    else link.removeAttribute('aria-current');
  }
}
window.addEventListener('scroll', markeerHoofdstuk, {passive: true});
markeerHoofdstuk();
