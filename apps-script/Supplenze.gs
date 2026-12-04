/**
 * Supplenze e pausa condivise tra le app Orario (Android, macOS, PWA).
 *
 * Lo script vive dentro il foglio dell'orario e risponde come app web:
 *   GET  ?token=…                      → supplenze e pausa
 *   POST {token, changes: [...]}       → aggiunge, modifica o cancella righe
 *   POST {token, pauses: [...]}        → sostituisce l'elenco delle pause
 *   POST {token, schoolYear: {...}}    → imposta inizio e fine delle lezioni (null le toglie)
 *
 * Le supplenze stanno nella scheda "Supplenze", una riga per ora:
 *   Data | Ora | Classe | Aula | Docente
 * "Libera" nella colonna Classe indica un'ora resa libera solo per quel giorno.
 * Le righe non vengono mai cancellate da sole: la scheda fa da storico dell'anno.
 *
 * Le pause (niente promemoria, Live Update né icona sul Mac) stanno nella scheda "Pausa":
 *   Dal | Al | Nome          → una riga per pausa, il nome è facoltativo (es. "Natale")
 *   Inizio lezioni | Fine lezioni (colonne E ed F) → fuori da queste date è tutto in pausa ("Vacanze")
 *
 * La chiave segreta NON sta qui (la repo è pubblica): va in Impostazioni progetto →
 * Proprietà script, con nome TOKEN. Istruzioni complete in README.md.
 */

const SHEET_NAME = 'Supplenze';
const HEADERS = ['Data', 'Ora', 'Classe', 'Aula', 'Docente'];
const FREE = 'Libera';
const PAUSE_SHEET_NAME = 'Pausa';
const PAUSE_HEADERS = ['Dal', 'Al', 'Nome'];
const SCHOOL_YEAR_HEADERS = ['Inizio lezioni', 'Fine lezioni'];
const SCHOOL_YEAR_COLUMN = 5; // E

function doGet(e) {
  if (!authorized(e.parameter.token)) return json({ error: 'unauthorized' });
  return json(state());
}

/** Tutto quello che leggono le app: supplenze, pause e anno scolastico. */
function state() {
  return { substitutions: readAll(), pauses: readPauses(), schoolYear: readSchoolYear() };
}

/**
 * changes: [{ date: "2026-10-22", hour: 2, title: "3B", room: "Lab 2", teacher: null, delete: false }]
 * hour parte da 1, come nel foglio. title vuoto o nullo = ora libera.
 */
function doPost(e) {
  const body = JSON.parse(e.postData.contents);
  if (!authorized(body.token)) return json({ error: 'unauthorized' });

  const lock = LockService.getScriptLock();
  lock.waitLock(10000);
  try {
    (body.changes || []).forEach(apply);
    sortRows();
    // Chiave presente (anche null o vuota) = sostituisci; assente = non toccare
    if ('pauses' in body) writePauses(body.pauses || []);
    if ('schoolYear' in body) writeSchoolYear(body.schoolYear);
  } finally {
    lock.releaseLock();
  }
  return json(state());
}

/** Da eseguire una volta a mano: chiede l'autorizzazione e crea le schede. */
function preparaFoglio() {
  getSheet();
  getPauseSheet();
}

/** [{from, to, name}] con date ISO, in ordine; le righe con date mancanti o invertite si saltano. */
function readPauses() {
  const sheet = getPauseSheet();
  if (sheet.getLastRow() < 2) return [];
  const range = sheet.getRange(2, 1, sheet.getLastRow() - 1, PAUSE_HEADERS.length);
  const display = range.getDisplayValues();
  return range.getValues()
    .map((row, i) => ({ from: toIsoDate(row[0]), to: toIsoDate(row[1]), name: String(display[i][2]).trim() || null }))
    .filter(pause => pause.from && pause.to && pause.from <= pause.to)
    .sort((a, b) => a.from.localeCompare(b.from));
}

function writePauses(pauses) {
  const sheet = getPauseSheet();
  if (sheet.getLastRow() >= 2) sheet.getRange(2, 1, sheet.getLastRow() - 1, PAUSE_HEADERS.length).clearContent();
  const rows = pauses
    .map(pause => ({ from: toIsoDate(pause.from), to: toIsoDate(pause.to), name: pause.name || '' }))
    .filter(pause => pause.from && pause.to && pause.from <= pause.to)
    .sort((a, b) => a.from.localeCompare(b.from))
    .map(pause => [fromIsoDate(pause.from), fromIsoDate(pause.to), pause.name]);
  if (rows.length === 0) return;
  sheet.getRange(2, 1, rows.length, 2).setNumberFormat('dd/mm/yyyy');
  sheet.getRange(2, 3, rows.length, 1).setNumberFormat('@');
  sheet.getRange(2, 1, rows.length, PAUSE_HEADERS.length).setValues(rows);
}

/** {start, end} con date ISO, oppure null se le due celle non sono compilate. */
function readSchoolYear() {
  const [start, end] = getPauseSheet().getRange(2, SCHOOL_YEAR_COLUMN, 1, 2).getValues()[0].map(toIsoDate);
  return start && end && start <= end ? { start, end } : null;
}

function writeSchoolYear(year) {
  const range = getPauseSheet().getRange(2, SCHOOL_YEAR_COLUMN, 1, 2);
  if (year && toIsoDate(year.start) && toIsoDate(year.end)) {
    range.setNumberFormat('dd/mm/yyyy').setValues([[fromIsoDate(toIsoDate(year.start)), fromIsoDate(toIsoDate(year.end))]]);
  } else {
    range.clearContent();
  }
}

function apply(change) {
  const sheet = getSheet();
  const rows = sheet.getLastRow() > 1 ? sheet.getRange(2, 1, sheet.getLastRow() - 1, 2).getValues() : [];
  const index = rows.findIndex(row => toIsoDate(row[0]) === change.date && Number(row[1]) === change.hour);

  if (change.delete) {
    if (index >= 0) sheet.deleteRow(index + 2);
    return;
  }
  const row = index >= 0 ? index + 2 : sheet.getLastRow() + 1;
  // Classe, Aula e Docente come testo: altrimenti Sheets trasforma un'aula "2.05" in un orario
  sheet.getRange(row, 3, 1, 3).setNumberFormat('@');
  sheet.getRange(row, 1, 1, HEADERS.length)
    .setValues([[fromIsoDate(change.date), change.hour, change.title || FREE, change.room || '', change.teacher || '']]);
}

function readAll() {
  const sheet = getSheet();
  if (sheet.getLastRow() < 2) return [];
  const range = sheet.getRange(2, 1, sheet.getLastRow() - 1, HEADERS.length);
  // Data e ora come valori, le colonne di testo come appaiono nel foglio
  const display = range.getDisplayValues();
  return range.getValues()
    .map((row, i) => [row[0], row[1], display[i][2], display[i][3], display[i][4]])
    .filter(row => toIsoDate(row[0]) && Number(row[1]) > 0)
    .map(([date, hour, title, room, teacher]) => {
      const name = String(title).trim();
      return {
        date: toIsoDate(date),
        hour: Number(hour),
        title: name && name.toLowerCase() !== FREE.toLowerCase() ? name : null,
        room: String(room).trim() || null,
        teacher: String(teacher).trim() || null,
      };
    });
}

function getSheet() {
  const spreadsheet = SpreadsheetApp.getActiveSpreadsheet();
  let sheet = spreadsheet.getSheetByName(SHEET_NAME);
  if (!sheet) {
    // In fondo: la prima scheda resta l'orario, che è quella pubblicata in CSV
    sheet = spreadsheet.insertSheet(SHEET_NAME, spreadsheet.getNumSheets());
    sheet.getRange(1, 1, 1, HEADERS.length).setValues([HEADERS]).setFontWeight('bold');
    sheet.setFrozenRows(1);
    sheet.getRange('A2:A').setNumberFormat('dd/mm/yyyy');
    sheet.getRange('C2:E').setNumberFormat('@');
  }
  return sheet;
}

function getPauseSheet() {
  const spreadsheet = SpreadsheetApp.getActiveSpreadsheet();
  let sheet = spreadsheet.getSheetByName(PAUSE_SHEET_NAME);
  if (!sheet) {
    sheet = spreadsheet.insertSheet(PAUSE_SHEET_NAME, spreadsheet.getNumSheets());
    sheet.setFrozenRows(1);
    sheet.getRange('A2:B').setNumberFormat('dd/mm/yyyy');
    sheet.getRange('C2:C').setNumberFormat('@');
    sheet.getRange('E2:F2').setNumberFormat('dd/mm/yyyy');
  }
  // Anche nelle schede create dalle versioni precedenti, che avevano solo Dal e Al
  if (sheet.getRange(1, 3).getValue() !== PAUSE_HEADERS[2]) {
    sheet.getRange(1, 1, 1, PAUSE_HEADERS.length).setValues([PAUSE_HEADERS]).setFontWeight('bold');
    sheet.getRange(1, SCHOOL_YEAR_COLUMN, 1, 2).setValues([SCHOOL_YEAR_HEADERS]).setFontWeight('bold');
  }
  return sheet;
}

function sortRows() {
  const sheet = getSheet();
  if (sheet.getLastRow() > 2) {
    sheet.getRange(2, 1, sheet.getLastRow() - 1, HEADERS.length).sort([{ column: 1 }, { column: 2 }]);
  }
}

/** Accetta date vere del foglio e testi "2026-10-22" o "22/10/2026" scritti a mano. */
function toIsoDate(value) {
  if (value instanceof Date) return Utilities.formatDate(value, Session.getScriptTimeZone(), 'yyyy-MM-dd');
  const text = String(value).trim();
  let match = text.match(/^(\d{4})-(\d{2})-(\d{2})$/);
  if (match) return text;
  match = text.match(/^(\d{1,2})\/(\d{1,2})\/(\d{4})$/);
  if (match) return `${match[3]}-${match[2].padStart(2, '0')}-${match[1].padStart(2, '0')}`;
  return null;
}

function fromIsoDate(text) {
  const [year, month, day] = text.split('-').map(Number);
  return new Date(year, month - 1, day);
}

function authorized(token) {
  const expected = PropertiesService.getScriptProperties().getProperty('TOKEN');
  return Boolean(expected) && token === expected;
}

function json(value) {
  return ContentService.createTextOutput(JSON.stringify(value)).setMimeType(ContentService.MimeType.JSON);
}
