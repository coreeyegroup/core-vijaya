import type { ImportColumn, ImportRow } from '../../api/generated/core-vijaya';

/** Reads the first sheet of an .xlsx file, or a .csv file, as plain text cells. Dates become YYYY-MM-DD. */
export async function readCells(file: File): Promise<string[][]> {
  if (/\.csv$/i.test(file.name)) {
    return parseCsv(await file.text());
  }
  if (!/\.xlsx$/i.test(file.name)) {
    throw new Error('Choose an Excel file (.xlsx) or a .csv file. For an old .xls file: open it in Excel and use Save as, Excel workbook.');
  }
  const { readSheet } = await import('read-excel-file/universal-single-thread');
  const rows = await readSheet(file);
  return rows.map((r) => r.map((c) => (c === null || c === undefined ? '' : c instanceof Date ? c.toISOString().slice(0, 10) : String(c).trim())));
}

export function parseCsv(text: string): string[][] {
  const t = text.replace(/^\uFEFF/, '');
  const comma = (t.split('\n', 1)[0].match(/;/g)?.length ?? 0) > (t.split('\n', 1)[0].match(/,/g)?.length ?? 0) ? ';' : ',';
  const rows: string[][] = [[]];
  let cell = '';
  let quoted = false;
  const end = () => { rows[rows.length - 1].push(cell.trim()); cell = ''; };
  for (let i = 0; i < t.length; i++) {
    const c = t[i];
    if (quoted) {
      if (c === '"' && t[i + 1] === '"') { cell += '"'; i++; } else if (c === '"') quoted = false; else cell += c;
    } else if (c === '"') quoted = true;
    else if (c === comma) end();
    else if (c === '\n') { end(); rows.push([]); } else if (c !== '\r') cell += c;
  }
  end();
  return rows;
}

const plain = (s: string) => s.toLowerCase().replaceAll(/[*:]/g, '').replaceAll(/\s+/g, ' ').trim();

/** The first line with at least two known headings is the heading line; lines above it (a title, an address) are ignored. */
export function findHeadings(cells: string[][], columns: ImportColumn[]): { line: number; map: Record<string, number> } {
  let best = { line: 0, map: {} as Record<string, number> };
  cells.slice(0, 10).forEach((row, line) => {
    const map: Record<string, number> = {};
    for (const exact of [true, false]) {
      columns.forEach((c) => {
        if (map[c.key!] !== undefined) return;
        const at = row.findIndex((h, i) => h && !Object.values(map).includes(i)
          && (exact ? plain(h) === plain(c.label!) : (c.aliases ?? []).includes(plain(h)) || plain(h) === plain(c.key!)));
        if (at >= 0) map[c.key!] = at;
      });
    }
    if (Object.keys(map).length > Object.keys(best.map).length) best = { line, map };
  });
  return best;
}

export function toRows(cells: string[][], headingLine: number, map: Record<string, number>): ImportRow[] {
  return cells.map((row, i) => ({ row, line: i + 1 })).slice(headingLine + 1)
    .map(({ row, line }) => ({ line, values: Object.fromEntries(Object.entries(map).filter(([, at]) => at >= 0).map(([k, at]) => [k, (row[at] ?? '').slice(0, 500)])) }))
    .filter((r) => Object.values(r.values).some((v) => v !== ''));
}

export async function downloadSheet(name: string, rows: string[][]): Promise<void> {
  const { default: writeXlsxFile } = await import('write-excel-file/universal-single-thread');
  const blob = await writeXlsxFile(rows.map((r, i) => r.map((value) => ({ value, type: String, ...(i === 0 ? { fontWeight: 'bold' as const } : {}) }))),
    { columns: rows[0].map((h) => ({ width: Math.max(14, h.length + 4) })) }).toBlob();
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = name;
  a.click();
  URL.revokeObjectURL(url);
}
