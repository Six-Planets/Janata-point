//! Knowledge book as a table: CSV export/import and JSONL export for AI training (UC-25).
//! Pure functions (no database), unit-tested below.

use serde_json::json;

/// CSV columns, in export order. Import accepts any order and ignores unknown columns.
pub const CSV_COLUMNS: [&str; 9] = ["id", "category", "question", "answer", "language", "tags", "active", "source", "updated_at"];

pub const LANGUAGES: [&str; 3] = ["bn", "en", "both"];
pub const MAX_QUESTION: usize = 500;
pub const MAX_ANSWER: usize = 4000;
pub const MAX_CATEGORY: usize = 60;
pub const MAX_IMPORT_ROWS: usize = 2000;

/// One knowledge row as exported.
#[derive(Debug, Clone, PartialEq)]
pub struct KbRow {
    pub id: String,
    pub category: String,
    pub question: String,
    pub answer: String,
    pub language: String,
    pub tags: Vec<String>,
    pub active: bool,
    pub source: String,
    pub updated_at: String,
}

/// One row parsed from an imported CSV (fields not in the file are `None`).
#[derive(Debug, Clone, PartialEq, Default)]
pub struct KbImport {
    pub line: usize,
    pub id: Option<String>,
    pub category: Option<String>,
    pub question: String,
    pub answer: String,
    pub language: Option<String>,
    pub tags: Option<Vec<String>>,
    pub active: Option<bool>,
}

fn cell(s: &str) -> String {
    if s.contains([',', '"', '\n', '\r']) || s.starts_with(' ') || s.ends_with(' ') {
        format!("\"{}\"", s.replace('"', "\"\""))
    } else {
        s.to_string()
    }
}

/// CSV with a UTF-8 BOM (so Excel shows Bangla correctly) and CRLF line ends.
pub fn to_csv(rows: &[KbRow]) -> String {
    let mut out = String::from("\u{feff}");
    out.push_str(&CSV_COLUMNS.join(","));
    out.push_str("\r\n");
    for r in rows {
        let fields = [
            r.id.clone(),
            r.category.clone(),
            r.question.clone(),
            r.answer.clone(),
            r.language.clone(),
            r.tags.join(", "),
            if r.active { "yes".into() } else { "no".into() },
            r.source.clone(),
            r.updated_at.clone(),
        ];
        out.push_str(&fields.iter().map(|f| cell(f)).collect::<Vec<_>>().join(","));
        out.push_str("\r\n");
    }
    out
}

/// JSONL in the common chat fine-tuning format: one `{"messages":[system,user,assistant]}` per line.
pub fn to_jsonl(rows: &[KbRow], system: &str) -> String {
    let mut out = String::new();
    for r in rows {
        let line = json!({
            "messages": [
                { "role": "system", "content": system },
                { "role": "user", "content": r.question },
                { "role": "assistant", "content": r.answer },
            ],
            "metadata": { "id": r.id, "category": r.category, "language": r.language, "tags": r.tags },
        });
        out.push_str(&line.to_string());
        out.push('\n');
    }
    out
}

/// RFC 4180 parser: quoted fields, doubled quotes, commas/newlines inside quotes, CRLF or LF.
/// Returns records with the line number each record starts on.
pub fn parse_csv(input: &str) -> Result<Vec<(usize, Vec<String>)>, String> {
    let text = input.strip_prefix('\u{feff}').unwrap_or(input);
    let mut records = Vec::new();
    let mut field = String::new();
    let mut record: Vec<String> = Vec::new();
    let mut in_quotes = false;
    let mut line = 1usize;
    let mut record_line = 1usize;
    let mut chars = text.chars().peekable();
    while let Some(c) = chars.next() {
        if in_quotes {
            match c {
                '"' if chars.peek() == Some(&'"') => {
                    field.push('"');
                    chars.next();
                }
                '"' => in_quotes = false,
                '\n' => {
                    line += 1;
                    field.push('\n');
                }
                '\r' => {}
                _ => field.push(c),
            }
            continue;
        }
        match c {
            '"' if field.is_empty() => in_quotes = true,
            ',' => record.push(std::mem::take(&mut field)),
            '\r' => {}
            '\n' => {
                record.push(std::mem::take(&mut field));
                if !(record.len() == 1 && record[0].is_empty()) {
                    records.push((record_line, std::mem::take(&mut record)));
                } else {
                    record.clear();
                }
                line += 1;
                record_line = line;
            }
            _ => field.push(c),
        }
    }
    if in_quotes {
        return Err(format!("A quoted cell starting on line {record_line} is never closed"));
    }
    if !field.is_empty() || !record.is_empty() {
        record.push(field);
        records.push((record_line, record));
    }
    Ok(records)
}

fn parse_bool(s: &str) -> Option<bool> {
    match s.trim().to_lowercase().as_str() {
        "" => None,
        "yes" | "y" | "true" | "1" | "on" | "active" | "হ্যাঁ" => Some(true),
        "no" | "n" | "false" | "0" | "off" | "inactive" | "না" => Some(false),
        _ => None,
    }
}

pub fn parse_tags(s: &str) -> Vec<String> {
    let mut out: Vec<String> = Vec::new();
    for t in s.split([',', ';', '|']) {
        let t = t.trim();
        if !t.is_empty() && t.chars().count() <= 40 && !out.iter().any(|x| x.eq_ignore_ascii_case(t)) {
            out.push(t.to_string());
        }
    }
    out.truncate(12);
    out
}

/// Validate one entry; returns cleaned (category, question, answer, language).
pub fn validate(category: &str, question: &str, answer: &str, language: &str) -> Result<(String, String, String, String), String> {
    let (q, a) = (question.trim().to_string(), answer.trim().to_string());
    let cat = category.trim();
    let cat = if cat.is_empty() { "General".to_string() } else { cat.to_string() };
    let lang = language.trim().to_lowercase();
    if q.is_empty() || a.is_empty() {
        return Err("Write both the question and the answer".into());
    }
    if q.chars().count() > MAX_QUESTION || a.chars().count() > MAX_ANSWER {
        return Err(format!("Too long (question {MAX_QUESTION}, answer {MAX_ANSWER} characters)"));
    }
    if cat.chars().count() > MAX_CATEGORY {
        return Err(format!("Category is longer than {MAX_CATEGORY} characters"));
    }
    if !LANGUAGES.contains(&lang.as_str()) {
        return Err("Language must be bn, en or both".into());
    }
    Ok((cat, q, a, lang))
}

/// Guess bn/en from the script used.
pub fn guess_language(text: &str) -> &'static str {
    if text.chars().any(|c| ('\u{0980}'..='\u{09FF}').contains(&c)) { "bn" } else { "en" }
}

/// Turn CSV text into import rows. Header must contain `question` and `answer`
/// (case-insensitive); everything else is optional. Bad rows are reported, not fatal.
pub fn rows_from_csv(input: &str) -> Result<(Vec<KbImport>, Vec<(usize, String)>), String> {
    let records = parse_csv(input)?;
    let Some(((_, header), body)) = records.split_first() else {
        return Err("The file is empty".into());
    };
    let names: Vec<String> = header.iter().map(|h| h.trim().to_lowercase()).collect();
    let col = |n: &str| names.iter().position(|h| h == n);
    let (Some(qi), Some(ai)) = (col("question"), col("answer")) else {
        return Err("The first row must name the columns and include question and answer".into());
    };
    if body.len() > MAX_IMPORT_ROWS {
        return Err(format!("Too many rows ({}); the limit is {MAX_IMPORT_ROWS} per file", body.len()));
    }
    let get = |r: &Vec<String>, i: Option<usize>| i.and_then(|i| r.get(i)).map(|s| s.trim().to_string());
    let mut ok = Vec::new();
    let mut errors = Vec::new();
    for (line, r) in body {
        if r.iter().all(|c| c.trim().is_empty()) {
            continue;
        }
        let question = get(r, Some(qi)).unwrap_or_default();
        let answer = get(r, Some(ai)).unwrap_or_default();
        let language = get(r, col("language")).filter(|s| !s.is_empty());
        let active = match get(r, col("active")) {
            Some(s) if !s.is_empty() => match parse_bool(&s) {
                Some(b) => Some(b),
                None => {
                    errors.push((*line, format!("active must be yes or no (got \"{s}\")")));
                    continue;
                }
            },
            _ => None,
        };
        let category = get(r, col("category")).filter(|s| !s.is_empty());
        let lang_for_check = language.clone().unwrap_or_else(|| guess_language(&question).to_string());
        if let Err(e) = validate(category.as_deref().unwrap_or(""), &question, &answer, &lang_for_check) {
            errors.push((*line, e));
            continue;
        }
        ok.push(KbImport {
            line: *line,
            id: get(r, col("id")).filter(|s| !s.is_empty()),
            category,
            question,
            answer,
            language,
            tags: get(r, col("tags")).map(|s| parse_tags(&s)),
            active,
        });
    }
    Ok((ok, errors))
}

#[cfg(test)]
mod tests {
    use super::*;

    fn row(q: &str, a: &str) -> KbRow {
        KbRow {
            id: "11111111-1111-1111-1111-111111111111".into(),
            category: "Timings".into(),
            question: q.into(),
            answer: a.into(),
            language: "en".into(),
            tags: vec!["friday".into(), "hours".into()],
            active: true,
            source: "manual".into(),
            updated_at: "2026-12-08T10:00:00Z".into(),
        }
    }

    #[test]
    fn csv_has_bom_header_and_escapes() {
        let csv = to_csv(&[row("Open on Friday?", "Yes, 9 am–6 pm, \"except Eid\",\nclosed on Eid day")]);
        assert!(csv.starts_with('\u{feff}'));
        assert!(csv.contains("id,category,question,answer,language,tags,active,source,updated_at\r\n"));
        assert!(csv.contains("\"Yes, 9 am–6 pm, \"\"except Eid\"\",\nclosed on Eid day\""));
        assert!(csv.contains(",\"friday, hours\",yes,manual,"));
    }

    #[test]
    fn csv_round_trips_through_the_importer() {
        let original = row("শুক্রবার কি কাজ করেন?", "হ্যাঁ, \"সকাল ৯টা\" থেকে,\nসন্ধ্যা ৬টা");
        let (rows, errs) = rows_from_csv(&to_csv(&[original.clone()])).unwrap();
        assert!(errs.is_empty(), "{errs:?}");
        assert_eq!(rows.len(), 1);
        assert_eq!(rows[0].id.as_deref(), Some(original.id.as_str()));
        assert_eq!(rows[0].question, original.question);
        assert_eq!(rows[0].answer, original.answer);
        assert_eq!(rows[0].tags.as_deref(), Some(&original.tags[..]));
        assert_eq!(rows[0].active, Some(true));
    }

    #[test]
    fn import_accepts_minimal_columns_any_order_and_reports_bad_rows() {
        let csv = "Answer,Question,Active\nWe close at 6 pm,When do you close?,yes\n,Missing answer,yes\nOK,Bad flag,maybe\n\n";
        let (rows, errs) = rows_from_csv(csv).unwrap();
        assert_eq!(rows.len(), 1);
        assert_eq!(rows[0].question, "When do you close?");
        assert_eq!(rows[0].id, None);
        assert_eq!(rows[0].category, None);
        assert_eq!(errs.len(), 2);
        assert_eq!(errs[0].0, 3);
        assert!(errs[1].1.contains("active must be yes or no"));
    }

    #[test]
    fn import_needs_question_and_answer_columns() {
        assert!(rows_from_csv("q,a\nx,y\n").is_err());
        assert!(rows_from_csv("").is_err());
        assert!(parse_csv("question,answer\n\"never closed,x\n").is_err());
    }

    #[test]
    fn jsonl_is_chat_finetune_format() {
        let out = to_jsonl(&[row("Q1", "A1"), row("Q2", "A2")], "You are Janata's assistant.");
        let lines: Vec<&str> = out.lines().collect();
        assert_eq!(lines.len(), 2);
        let v: serde_json::Value = serde_json::from_str(lines[0]).unwrap();
        assert_eq!(v["messages"][0]["role"], "system");
        assert_eq!(v["messages"][1]["content"], "Q1");
        assert_eq!(v["messages"][2]["role"], "assistant");
        assert_eq!(v["metadata"]["category"], "Timings");
    }

    #[test]
    fn tags_and_language_helpers() {
        assert_eq!(parse_tags("ac; AC , gas | , refill"), vec!["ac", "gas", "refill"]);
        assert_eq!(guess_language("এসি সার্ভিস"), "bn");
        assert_eq!(guess_language("AC service"), "en");
        assert!(validate("", "q", "a", "both").is_ok());
        assert!(validate("", "q", "a", "fr").is_err());
    }
}
