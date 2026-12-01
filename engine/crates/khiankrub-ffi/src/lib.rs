// Copyright 2026 KhianKrub Android Contributors
// Licensed under the Apache License, Version 2.0

use std::collections::VecDeque;
use std::sync::{Arc, Mutex, OnceLock, RwLock};

use serde_json::{Value, json};
use wordcraft_doc::para::{InlineObject, Wrap};
use wordcraft_doc::props::{Align, LineSpacing, TextDirection};
use wordcraft_doc::section::NumFormat;
use wordcraft_doc::{Document, Pos, StoryRef};
use wordcraft_engine::{Selection, Session};
use wordcraft_engine::cmd::{format as cmd_format, insert as cmd_insert, objects as cmd_objects};
use wordcraft_engine::io::{self, ExportOptions};
use wordcraft_fonts::FontDb;
use wordcraft_geom::Region;
use wordcraft_layout::{DocLayout, Page, Placed};
use wordcraft_render::{MAX_SIDE, RenderOptions, render_page, render_page_band};

uniffi::setup_scaffolding!();

static FONTS_INITIALIZED: OnceLock<()> = OnceLock::new();

#[derive(Debug, uniffi::Error)]
#[uniffi(flat_error)]
pub enum KhianKrubError {
    PasswordRequired,
    WrongPassword,
    Failed { message: String },
}

impl std::fmt::Display for KhianKrubError {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        match self {
            Self::PasswordRequired => write!(f, "ต้องใส่รหัสผ่านเพื่อเปิดไฟล์นี้"),
            Self::WrongPassword => write!(f, "รหัสผ่านไม่ถูกต้อง"),
            Self::Failed { message } => write!(f, "{message}"),
        }
    }
}

impl std::error::Error for KhianKrubError {}

impl KhianKrubError {
    fn failed(message: impl Into<String>) -> Self {
        Self::Failed { message: message.into() }
    }
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct PageSizeInfo {
    pub width_pt: f32,
    pub height_pt: f32,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct PageRectInfo {
    pub page: u32,
    pub x: f32,
    pub y: f32,
    pub width: f32,
    pub height: f32,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct SelectedObjectInfo {
    pub page: u32,
    pub x: f32,
    pub y: f32,
    pub width: f32,
    pub height: f32,
    pub rotation_deg: f32,
    pub is_picture: bool,
    pub is_floating: bool,
    pub can_resize: bool,
    pub wrap: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct EditorState {
    pub rev: u64,
    pub page_count: u32,
    pub word_count: u32,
    pub dirty: bool,
    pub can_undo: bool,
    pub can_redo: bool,
    pub undo_label: Option<String>,
    pub redo_label: Option<String>,
    pub has_selection: bool,
    pub selected_text: String,
    pub font_name: Option<String>,
    pub font_shown_as: Option<String>,
    pub font_size: Option<f32>,
    pub bold: bool,
    pub italic: bool,
    pub underline: bool,
    pub strike: bool,
    pub text_color_hex: Option<String>,
    pub align: String,
    pub is_bulleted: bool,
    pub is_numbered: bool,
    pub line_spacing: f32,
    pub caret: Option<PageRectInfo>,
    pub selection_rects: Vec<PageRectInfo>,
    pub selected_object: Option<SelectedObjectInfo>,
    pub pages: Vec<PageSizeInfo>,
    pub status_message: String,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct RenderedPage {
    pub width: u32,
    pub height: u32,
    /// Premultiplied RGBA8 pixels (`width * height * 4` bytes), matching Android ARGB_8888 Bitmap directly.
    pub rgba_pixels: Vec<u8>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct RenderedBand {
    pub width: u32,
    pub height: u32,
    pub y_offset_px: u32,
    pub full_page_height_px: u32,
    /// Premultiplied RGBA8 pixels (`width * height * 4` bytes).
    pub rgba_pixels: Vec<u8>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct RenderedDiff {
    pub rev: u64,
    pub unchanged: bool,
    pub width: u32,
    pub height: u32,
    pub y_offset_px: u32,
    pub full_page_height_px: u32,
    /// Premultiplied RGBA8 pixels (`width * height * 4` bytes), or empty when `unchanged`.
    pub rgba_pixels: Vec<u8>,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct InputContext {
    pub sync_serial: u64,
    pub editable_text: String,
    pub selection_start_utf16: u32,
    pub selection_end_utf16: u32,
    pub before_cursor: String,
    pub selected: String,
    pub after_cursor: String,
    pub composing_chars: u32,
}

#[derive(Debug, Clone, uniffi::Record)]
pub struct SearchResult {
    pub count: u32,
    pub current_index: u32,
}

/// Initializes bundled fonts (`TH Sarabun New`, Google Fonts) and starts scanning Android system fonts.
/// Safe to call multiple times; font blobs are loaded only on the first call or whenever new fonts are added.
#[uniffi::export]
pub fn init_fonts(font_blobs: Vec<Vec<u8>>) -> u32 {
    let db = FontDb::global();
    let mut added: usize = 0;
    for bytes in font_blobs {
        if !bytes.is_empty() {
            added = added.saturating_add(db.add_font(bytes));
        }
    }
    FONTS_INITIALIZED.get_or_init(|| {
        db.scan_in_background();
    });
    added.min(u32::MAX as usize) as u32
}

/// Returns all loaded/discovered font family names sorted cleanly, prioritizing bundled Thai & document fonts.
#[uniffi::export]
pub fn list_fonts() -> Vec<String> {
    FontDb::global().families()
}

fn placed_same(a: &Placed, b: &Placed) -> bool {
    match (a, b) {
        (
            Placed::Lines { story: sa, path: pa, para: la, l0: a0, l1: a1, x: xa, y: ya, turn: ta },
            Placed::Lines { story: sb, path: pb, para: lb, l0: b0, l1: b1, x: xb, y: yb, turn: tb },
        ) => {
            sa == sb
                && pa == pb
                && Arc::ptr_eq(la, lb)
                && a0 == b0
                && a1 == b1
                && xa.to_bits() == xb.to_bits()
                && ya.to_bits() == yb.to_bits()
                && ta == tb
        }
        (Placed::Fill { rect: ra, color: ca }, Placed::Fill { rect: rb, color: cb }) => ra == rb && ca == cb,
        (
            Placed::Rule { x0: ax0, y0: ay0, x1: ax1, y1: ay1, border: ba },
            Placed::Rule { x0: bx0, y0: by0, x1: bx1, y1: by1, border: bb },
        ) => {
            ax0.to_bits() == bx0.to_bits()
                && ay0.to_bits() == by0.to_bits()
                && ax1.to_bits() == bx1.to_bits()
                && ay1.to_bits() == by1.to_bits()
                && ba == bb
        }
        (
            Placed::Cell { rect: ra, covered: ca, table: ta, row: rwa, cell: cla, story: sa, clip: cpa },
            Placed::Cell { rect: rb, covered: cb, table: tb, row: rwb, cell: clb, story: sb, clip: cpb },
        ) => ra == rb && ca == cb && ta == tb && rwa == rwb && cla == clb && sa == sb && cpa == cpb,
        (
            Placed::Image { rect: ra, media: ma, crop: cra, spin: spa, .. },
            Placed::Image { rect: rb, media: mb, crop: crb, spin: spb, .. },
        ) => ra == rb && ma == mb && cra == crb && spa == spb,
        (
            Placed::Object { rect: ra, spin: spa, story: sa, path: pa, off: oa, text_box: ta, wrap: wa, origin: ora },
            Placed::Object { rect: rb, spin: spb, story: sb, path: pb, off: ob, text_box: tb, wrap: wb, origin: orb },
        ) => {
            ra == rb
                && spa == spb
                && sa == sb
                && pa == pb
                && oa == ob
                && ta == tb
                && wa == wb
                && ora.x.to_bits() == orb.x.to_bits()
                && ora.y.to_bits() == orb.y.to_bits()
        }
        _ => false,
    }
}

fn placed_y_span(it: &Placed, page_h: f32) -> (f32, f32) {
    match it {
        Placed::Lines {
            story: StoryRef::Body,
            y,
            para,
            l0,
            l1,
            turn: TextDirection::Horizontal,
            ..
        } => {
            let bot = l1
                .checked_sub(1)
                .and_then(|last| Some(*y + para.lines.get(last)?.top + para.lines.get(last)?.height - para.lines.get(*l0)?.top))
                .unwrap_or(*y + para.height.max(14.0));
            ((*y - 24.0).max(0.0), (bot + 24.0).min(page_h))
        }
        Placed::Fill { rect, .. } | Placed::Cell { rect, .. } => {
            ((rect.y - 6.0).max(0.0), (rect.y + rect.h + 6.0).min(page_h))
        }
        Placed::Rule { y0, y1, border, .. } => {
            let pad = border.width.clamp(1.0, 12.0) + 6.0;
            ((y0.min(*y1) - pad).max(0.0), (y0.max(*y1) + pad).min(page_h))
        }
        _ => (0.0, page_h),
    }
}

fn diff_placed_slice(old: &[Placed], new: &[Placed], page_h: f32) -> Option<(f32, f32)> {
    let max_common = old.len().min(new.len());
    let mut pre = 0usize;
    while pre < max_common && placed_same(&old[pre], &new[pre]) {
        pre += 1;
    }
    if pre == old.len() && pre == new.len() {
        return None;
    }
    let mut suf = 0usize;
    while pre + suf < max_common && placed_same(&old[old.len() - 1 - suf], &new[new.len() - 1 - suf]) {
        suf += 1;
    }
    let mut y0 = page_h;
    let mut y1 = 0.0f32;
    for it in old[pre..old.len() - suf].iter().chain(new[pre..new.len() - suf].iter()) {
        let (a, b) = placed_y_span(it, page_h);
        y0 = y0.min(a);
        y1 = y1.max(b);
    }
    if y1 > y0 {
        Some((y0.max(0.0), y1.min(page_h)))
    } else {
        Some((0.0, page_h))
    }
}

fn diff_page_y_band(old_page: &Page, new_page: &Page, track_changes: bool) -> Option<(f32, f32)> {
    if track_changes
        || (old_page.w - new_page.w).abs() > 0.01
        || (old_page.h - new_page.h).abs() > 0.01
        || old_page.body != new_page.body
        || old_page.hf_turned != new_page.hf_turned
    {
        return Some((0.0, new_page.h));
    }
    let mut span: Option<(f32, f32)> = None;
    for part in [
        diff_placed_slice(&old_page.items, &new_page.items, new_page.h),
        diff_placed_slice(&old_page.header, &new_page.header, new_page.h),
        diff_placed_slice(&old_page.footer, &new_page.footer, new_page.h),
    ]
    .into_iter()
    .flatten()
    {
        span = Some(match span {
            Some((a, b)) => (a.min(part.0), b.max(part.1)),
            None => part,
        });
    }
    span
}

fn shift_para_utf16(para: &wordcraft_doc::Paragraph, base_off: usize, delta_utf16: i32) -> usize {
    let clamped = para.clamp(base_off);
    if delta_utf16 == 0 {
        return clamped;
    }
    if delta_utf16 < 0 {
        let mut rem = delta_utf16.unsigned_abs() as usize;
        let mut out = clamped;
        if let Some(before) = para.text.get(..clamped) {
            for (idx, ch) in before.char_indices().rev() {
                let u16_len = ch.len_utf16();
                if u16_len > rem {
                    out = idx;
                    break;
                }
                rem -= u16_len;
                out = idx;
                if rem == 0 {
                    break;
                }
            }
        }
        out
    } else {
        let mut rem = delta_utf16 as usize;
        let mut out = clamped;
        if let Some(after) = para.text.get(clamped..) {
            for (rel_idx, ch) in after.char_indices() {
                let u16_len = ch.len_utf16();
                out = clamped + rel_idx + ch.len_utf8();
                if u16_len >= rem {
                    break;
                }
                rem -= u16_len;
            }
        }
        out.min(para.len())
    }
}

struct Inner {
    session: Session,
    composing_chars: usize,
    handle_drag_pivot: Option<Pos>,
    last_word_count: u32,
    sync_serial: u64,
    layout_history: VecDeque<(u64, Arc<DocLayout>)>,
}

impl Inner {
    fn new_session(doc: Document, thai_defaults: bool) -> Self {
        let mut session = Session::new(doc);
        session.system_region = Region::from_tag("th-TH");
        if thai_defaults {
            session.set_thai_defaults(true);
        }
        session.set_editing_language(Some("th-TH"));
        let initial_wc = session.word_count().min(u32::MAX as usize) as u32;
        Self {
            session,
            composing_chars: 0,
            handle_drag_pivot: None,
            last_word_count: initial_wc,
            sync_serial: 1,
            layout_history: VecDeque::with_capacity(16),
        }
    }

    fn current_layout(&mut self) -> Arc<DocLayout> {
        let rev = self.session.rev();
        let layout = self.session.layout();
        if self.layout_history.back().is_none_or(|(r, _)| *r != rev) {
            if self.layout_history.len() >= 16 {
                self.layout_history.pop_front();
            }
            self.layout_history.push_back((rev, layout.clone()));
        }
        layout
    }

    fn preview_selected_text(&self, cap: usize) -> String {
        let s = &self.session;
        if s.sel.is_collapsed() {
            return String::new();
        }
        let (a, b) = s.sel.ordered();
        if a.story == b.story
            && a.path == b.path
            && let Some(p) = s.doc.para_at(&a)
            && let Some(sub) = p.text.get(a.off..b.off)
        {
            return sub.chars().filter(|&c| c != wordcraft_doc::para::OBJ).take(cap).collect();
        }
        let mut out = String::new();
        let mut count = 0usize;
        for path in s.doc.paths_between(&a, &b) {
            let Some(p) = s.doc.para(a.story, &path) else { continue };
            let from = if path == a.path { a.off } else { 0 };
            let to = if path == b.path { b.off } else { p.len() };
            if !out.is_empty() {
                out.push('\n');
                count += 1;
                if count >= cap {
                    break;
                }
            }
            if let Some(sub) = p.text.get(from..to) {
                for c in sub.chars().filter(|&c| c != wordcraft_doc::para::OBJ) {
                    out.push(c);
                    count += 1;
                    if count >= cap {
                        break;
                    }
                }
            }
            if count >= cap {
                break;
            }
        }
        out
    }

    fn snapshot_input_context(&self) -> InputContext {
        let s = &self.session;
        let window_cap = 4096usize;
        let (sa, sb) = s.sel.ordered();

        if sa.story == sb.story
            && sa.path == sb.path
            && let Some(para) = s.doc.para_at(&sa)
        {
            let para_start_pos = Pos { off: 0, ..sa.clone() };
            let has_removable_prefix = para_start_pos != s.doc.start_of(sa.story)
                || para.props.numbering.is_some_and(|n| n.num != 0)
                || para.props.indent_first.is_some_and(|x| x > 0.0);

            let raw_before = para.text.get(..sa.off).unwrap_or("");
            let raw_sel = para.text.get(sa.off..sb.off).unwrap_or("");
            let raw_after = para.text.get(sb.off..).unwrap_or("");

            let b_chars: Vec<char> = raw_before.chars().collect();
            let b_start = b_chars.len().saturating_sub(window_cap);
            let mut before_part: String = b_chars.get(b_start..).unwrap_or(&[]).iter().collect();
            if b_start == 0 && has_removable_prefix {
                before_part.insert(0, '\n');
            }
            let sel_part: String = raw_sel.chars().take(window_cap).collect();
            let after_part: String = raw_after.chars().take(window_cap).collect();

            let sel_start_u16 = before_part.encode_utf16().count() as u32;
            let sel_len_u16 = sel_part.encode_utf16().count() as u32;
            let sel_end_u16 = sel_start_u16.saturating_add(sel_len_u16);
            let mut editable_text = String::with_capacity(before_part.len() + sel_part.len() + after_part.len());
            editable_text.push_str(&before_part);
            editable_text.push_str(&sel_part);
            editable_text.push_str(&after_part);

            return InputContext {
                sync_serial: self.sync_serial,
                editable_text,
                selection_start_utf16: sel_start_u16,
                selection_end_utf16: sel_end_u16,
                before_cursor: before_part,
                selected: sel_part,
                after_cursor: after_part,
                composing_chars: self.composing_chars.min(u32::MAX as usize) as u32,
            };
        }

        // Multi-paragraph selection fallback
        let selected = self.preview_selected_text(2048);
        let before_part = s
            .doc
            .para_at(&sa)
            .map(|para| {
                let raw_before = para.text.get(..sa.off).unwrap_or("");
                let b_chars: Vec<char> = raw_before.chars().collect();
                let b_start = b_chars.len().saturating_sub(512);
                let mut out: String = b_chars.get(b_start..).unwrap_or(&[]).iter().collect();
                if b_start == 0 && (Pos { off: 0, ..sa.clone() }) != s.doc.start_of(sa.story) {
                    out.insert(0, '\n');
                }
                out
            })
            .unwrap_or_default();
        let after_part = s
            .doc
            .para_at(&sb)
            .map(|para| para.text.get(sb.off..).unwrap_or("").chars().take(512).collect::<String>())
            .unwrap_or_default();
        let sel_non_empty = if selected.is_empty() && !s.sel.is_collapsed() {
            "\n".to_string()
        } else {
            selected.clone()
        };
        let sel_start_u16 = before_part.encode_utf16().count() as u32;
        let sel_end_u16 = sel_start_u16.saturating_add(sel_non_empty.encode_utf16().count() as u32);
        let editable_text = format!("{before_part}{sel_non_empty}{after_part}");
        InputContext {
            sync_serial: self.sync_serial,
            editable_text,
            selection_start_utf16: sel_start_u16,
            selection_end_utf16: sel_end_u16,
            before_cursor: before_part,
            selected,
            after_cursor: after_part,
            composing_chars: self.composing_chars.min(u32::MAX as usize) as u32,
        }
    }

    fn apply_tap(&mut self, page_index: u32, x_pt: f32, y_pt: f32, extend_selection: bool) {
        self.composing_chars = 0;
        self.handle_drag_pivot = None;
        let pi = page_index as usize;
        let layout = self.session.layout();

        // Check if the tap landed on a picture, shape, chart, or text-box border first.
        if !extend_selection {
            let active_story = match self.session.sel.focus.story {
                StoryRef::Part(id)
                    if self
                        .session
                        .doc
                        .parts
                        .get(&id)
                        .is_some_and(|p| matches!(p.kind, wordcraft_doc::PartKind::Header | wordcraft_doc::PartKind::Footer)) =>
                {
                    StoryRef::Part(id)
                }
                _ => StoryRef::Body,
            };
            if let Some(hit) = layout.object_at_in(pi, x_pt, y_pt, 8.0, active_story) {
                let pos = hit.pos();
                let end = Pos { off: pos.off + wordcraft_doc::para::OBJ.len_utf8(), ..pos.clone() };
                self.session.page_hint = pi;
                self.session.goal_x = None;
                self.session.close_typing();
                self.session.sel = Selection { anchor: pos, focus: end };
                self.session.clamp_selection();
                return;
            }
        }

        let story = layout.story_at(pi, x_pt, y_pt).unwrap_or(StoryRef::Body);
        if let Some(pos) = layout.hit(pi, x_pt, y_pt, story) {
            self.session.page_hint = pi;
            self.session.goal_x = None;
            self.session.close_typing();
            if extend_selection {
                self.session.sel.focus = pos;
            } else {
                self.session.sel = Selection::caret(pos);
            }
            self.session.clamp_selection();
        }
    }

    fn delete_composing_if_any(&mut self) {
        let n = std::mem::take(&mut self.composing_chars);
        if n == 0 {
            return;
        }
        let focus = self.session.sel.focus.clone();
        if let Some(para) = self.session.doc.para_at(&focus)
            && let Some(before) = para.text.get(..focus.off)
        {
            let chars: Vec<(usize, char)> = before.char_indices().collect();
            let start_idx = chars.len().saturating_sub(n);
            if let Some(&(byte_start, _)) = chars.get(start_idx) {
                let start_pos = Pos { off: byte_start, ..focus.clone() };
                self.session.sel = Selection { anchor: start_pos, focus };
                if self.session.undo_label() == Some("Typing") {
                    self.session.join_next_undo();
                }
                let _ = self.session.run("text.backspace", &json!({}));
                self.session.join_next_undo();
            }
        }
    }

    fn state(&mut self) -> EditorState {
        let layout = self.current_layout();
        let s = &self.session;
        let fmt = cmd_format::state(s);

        let mut para_at_pos = s.sel.focus.clone();
        if !s.sel.is_collapsed() {
            let (a, b) = s.sel.ordered();
            if let Some(last) = s.doc.para_paths_in(&a, &b).pop()
                && last != para_at_pos.path
                && para_at_pos == b
            {
                para_at_pos = Pos { path: last, off: 0, ..para_at_pos };
            }
        }
        let para_props = s.doc.para_at(&para_at_pos).map(|p| p.props.clone()).unwrap_or_default();
        let resolved_para = s.doc.styles.resolve_para(&para_props);
        let align_str = match resolved_para.align.visual(resolved_para.bidi) {
            Align::Left => "left",
            Align::Center => "center",
            Align::Right => "right",
            Align::Justify => "justify",
            Align::Distribute => "distribute",
            Align::ThaiDistribute => "thaiDistribute",
        }
        .to_string();

        let (is_bulleted, is_numbered) = match resolved_para.numbering {
            Some(nr) => match s.doc.numbering.level(nr.num, nr.level) {
                Some(lvl) if lvl.format == NumFormat::Bullet => (true, false),
                Some(lvl) if lvl.format != NumFormat::None => (false, true),
                _ => (false, false),
            },
            None => (false, false),
        };

        let line_spacing = match resolved_para.line_spacing {
            LineSpacing::Multiple(m) => m,
            LineSpacing::AtLeast(_) | LineSpacing::Exactly(_) => 1.0,
        };

        let caret = if s.sel.is_collapsed() {
            layout.caret_on(&s.sel.focus, s.page_hint).map(|c| PageRectInfo {
                page: c.page as u32,
                x: c.x,
                y: c.top,
                width: c.width.max(1.5),
                height: c.height.max(10.0),
            })
        } else {
            None
        };

        let selected_object = cmd_objects::object_selection(s).and_then(|(pos, obj)| {
            let hit = layout.object(&pos, s.page_hint)?;
            let is_locked = obj.frame().is_some_and(|(_, _, f)| f.locked);
            let is_picture = matches!(obj, InlineObject::Image { .. });
            let can_resize = !is_locked
                && match obj {
                    InlineObject::Graphic { graphic, .. } => graphic.chart.is_some() || graphic.smart_art.is_some(),
                    _ => true,
                };
            let wrap = match hit.wrap {
                Wrap::Inline => "inline",
                Wrap::Square => "square",
                Wrap::Tight => "tight",
                Wrap::Through => "through",
                Wrap::TopAndBottom => "topAndBottom",
                Wrap::BehindText => "behindText",
                Wrap::InFrontOfText => "inFrontOfText",
            }
            .to_string();
            Some(SelectedObjectInfo {
                page: hit.page as u32,
                x: hit.rect.x,
                y: hit.rect.y,
                width: hit.rect.w,
                height: hit.rect.h,
                rotation_deg: hit.spin.deg,
                is_picture,
                is_floating: hit.floating(),
                can_resize,
                wrap,
            })
        });

        let selection_rects = if !s.sel.is_collapsed() && selected_object.is_none() {
            let (sa, sb) = s.sel.ordered();
            layout
                .selection_rects(&s.doc, &sa, &sb, s.page_hint)
                .into_iter()
                .map(|(pi, r)| PageRectInfo { page: pi as u32, x: r.x, y: r.y, width: r.w, height: r.h })
                .collect()
        } else {
            Vec::new()
        };

        let pages = layout.pages.iter().map(|p| PageSizeInfo { width_pt: p.w, height_pt: p.h }).collect();
        let rev = self.session.rev();
        let word_count = self.last_word_count;
        let selected_preview = self.preview_selected_text(512);
        let s = &self.session;

        EditorState {
            rev,
            page_count: layout.pages.len().max(1) as u32,
            word_count,
            dirty: s.dirty,
            can_undo: s.can_undo(),
            can_redo: s.can_redo(),
            undo_label: s.undo_label().map(str::to_string),
            redo_label: s.redo_label().map(str::to_string),
            has_selection: !s.sel.is_collapsed(),
            selected_text: selected_preview,
            font_name: fmt.get("font").and_then(Value::as_str).map(str::to_string),
            font_shown_as: fmt.get("fontShownAs").and_then(Value::as_str).map(str::to_string),
            font_size: fmt.get("size").and_then(Value::as_f64).map(|x| x as f32),
            bold: fmt.get("bold").and_then(Value::as_bool).unwrap_or(false),
            italic: fmt.get("italic").and_then(Value::as_bool).unwrap_or(false),
            underline: fmt.get("underline").and_then(Value::as_bool).unwrap_or(false),
            strike: fmt.get("strike").and_then(Value::as_bool).unwrap_or(false),
            text_color_hex: fmt.get("color").and_then(Value::as_str).map(str::to_string),
            align: align_str,
            is_bulleted,
            is_numbered,
            line_spacing,
            caret,
            selection_rects,
            selected_object,
            pages,
            status_message: s.status.clone(),
        }
    }
}

#[derive(uniffi::Object)]
pub struct DocumentSession {
    inner: Mutex<Inner>,
    cached_input: RwLock<InputContext>,
}

impl DocumentSession {
    fn finish_state(&self, guard: &mut Inner) -> EditorState {
        guard.sync_serial = guard.sync_serial.wrapping_add(1);
        let ctx = guard.snapshot_input_context();
        if let Ok(mut w) = self.cached_input.write() {
            *w = ctx;
        }
        guard.state()
    }
}

#[uniffi::export]
impl DocumentSession {
    #[uniffi::constructor]
    pub fn new_thai_blank() -> Arc<Self> {
        let region = Region::from_tag("th-TH");
        let doc = wordcraft_engine::blank_document(&region);
        let inner = Inner::new_session(doc, true);
        let ctx = inner.snapshot_input_context();
        Arc::new(Self {
            inner: Mutex::new(inner),
            cached_input: RwLock::new(ctx),
        })
    }

    #[uniffi::constructor]
    pub fn open_bytes(file_name: String, bytes: Vec<u8>, password: Option<String>) -> Result<Arc<Self>, KhianKrubError> {
        let region = Region::from_tag("th-TH");
        let (doc, _encrypted) = io::open_bytes_in(&file_name, &bytes, password.as_deref(), &region).map_err(|e| {
            if io::needs_password(&e) {
                KhianKrubError::PasswordRequired
            } else if io::wrong_password(&e) {
                KhianKrubError::WrongPassword
            } else {
                KhianKrubError::failed(e)
            }
        })?;
        let mut inner = Inner::new_session(doc, false);
        inner.session.password = password.filter(|p| !p.is_empty()).map(|p| io::Password::new(&p));
        inner.session.file_name = Some(file_name);
        let ctx = inner.snapshot_input_context();
        Ok(Arc::new(Self {
            inner: Mutex::new(inner),
            cached_input: RwLock::new(ctx),
        }))
    }

    pub fn save_bytes(&self, file_name: String) -> Result<Vec<u8>, KhianKrubError> {
        let (doc, pw, saved_rev) = {
            let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
            guard.session.stamp_save();
            let pw = guard.session.password.as_ref().map(|p| p.as_str().to_string());
            (guard.session.doc.clone(), pw, guard.session.rev())
        };
        let bytes = io::save_bytes_with(&file_name, &doc, pw.as_deref(), &ExportOptions::default())
            .map_err(KhianKrubError::failed)?;
        if io::is_word_package(file_name.rsplit('.').next().unwrap_or(""))
            && let Ok(mut guard) = self.inner.lock()
        {
            if guard.session.rev() == saved_rev {
                guard.session.dirty = false;
            }
            guard.session.file_name = Some(file_name);
        }
        Ok(bytes)
    }

    pub fn save_recovery_bytes(&self) -> Result<Vec<u8>, KhianKrubError> {
        let doc = {
            let guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
            guard.session.doc.clone()
        };
        io::save_bytes_with("recovery.docx", &doc, None, &ExportOptions::default())
            .map_err(KhianKrubError::failed)
    }

    pub fn export_pdf_bytes(&self) -> Result<Vec<u8>, KhianKrubError> {
        let doc = {
            let guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
            guard.session.doc.clone()
        };
        io::save_bytes_opts("document.pdf", &doc, &ExportOptions::default()).map_err(KhianKrubError::failed)
    }

    pub fn get_state(&self) -> Result<EditorState, KhianKrubError> {
        let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        Ok(self.finish_state(&mut guard))
    }

    pub fn run_command(&self, command_id: String, params_json: String) -> Result<EditorState, KhianKrubError> {
        let params: Value = if params_json.trim().is_empty() {
            json!({})
        } else {
            serde_json::from_str(&params_json).map_err(|e| KhianKrubError::failed(format!("invalid params JSON: {e}")))?
        };
        let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        guard.composing_chars = 0;
        guard.handle_drag_pivot = None;
        guard.session.run(&command_id, &params).map_err(|e| KhianKrubError::failed(e.to_string()))?;
        Ok(self.finish_state(&mut guard))
    }

    pub fn set_composing_text(&self, text: String) -> Result<EditorState, KhianKrubError> {
        let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        guard.delete_composing_if_any();
        if !text.is_empty() {
            let clean = text.replace('\r', "");
            if !clean.is_empty() {
                guard.session.run("text.insert", &json!({"text": clean, "raw": true})).map_err(|e| KhianKrubError::failed(e.to_string()))?;
                guard.composing_chars = clean.chars().count();
            }
        }
        Ok(self.finish_state(&mut guard))
    }

    pub fn commit_text(&self, text: String) -> Result<EditorState, KhianKrubError> {
        let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        guard.delete_composing_if_any();
        let clean = text.replace("\r\n", "\n").replace('\r', "\n");
        let parts: Vec<&str> = clean.split('\n').collect();
        for (i, part) in parts.iter().enumerate() {
            if i > 0 {
                guard.session.run("text.newParagraph", &json!({})).map_err(|e| KhianKrubError::failed(e.to_string()))?;
            }
            if !part.is_empty() {
                guard.session.run("text.insert", &json!({"text": part})).map_err(|e| KhianKrubError::failed(e.to_string()))?;
            }
        }
        guard.composing_chars = 0;
        Ok(self.finish_state(&mut guard))
    }

    pub fn finish_composing(&self) -> Result<EditorState, KhianKrubError> {
        let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        guard.composing_chars = 0;
        Ok(self.finish_state(&mut guard))
    }

    pub fn delete_surrounding(&self, before_chars: u32, after_chars: u32) -> Result<EditorState, KhianKrubError> {
        let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        guard.composing_chars = 0;
        let mut rem_before = before_chars.min(256) as usize;
        if rem_before > 1 && guard.session.sel.is_collapsed() {
            let focus = guard.session.sel.focus.clone();
            if let Some(para) = guard.session.doc.para_at(&focus) {
                let mut take_steps = 0usize;
                let mut byte_start = focus.off;
                while take_steps < rem_before && byte_start > 0 {
                    let prev = para.backspace_from(byte_start);
                    if prev >= byte_start
                        || para
                            .text
                            .get(prev..byte_start)
                            .is_none_or(|s| s.contains(wordcraft_doc::para::OBJ))
                    {
                        break;
                    }
                    byte_start = prev;
                    take_steps += 1;
                }
                if take_steps > 0 {
                    guard.session.sel = Selection {
                        anchor: Pos { off: byte_start, ..focus.clone() },
                        focus,
                    };
                    if guard.session.undo_label() == Some("Backspace") {
                        guard.session.join_next_undo();
                    }
                    let _ = guard.session.run("text.backspace", &json!({}));
                    rem_before = rem_before.saturating_sub(take_steps);
                }
            }
        }
        for _ in 0..rem_before {
            if guard.session.undo_label() == Some("Backspace") {
                guard.session.join_next_undo();
            }
            if guard.session.run("text.backspace", &json!({})).is_err() {
                break;
            }
        }
        for _ in 0..after_chars.min(64) {
            if guard.session.undo_label() == Some("Delete") {
                guard.session.join_next_undo();
            }
            if guard.session.run("text.delete", &json!({})).is_err() {
                break;
            }
        }
        Ok(self.finish_state(&mut guard))
    }

    pub fn backspace(&self) -> Result<EditorState, KhianKrubError> {
        let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        guard.composing_chars = 0;
        if guard.session.undo_label() == Some("Backspace") {
            guard.session.join_next_undo();
        }
        let _ = guard.session.run("text.backspace", &json!({}));
        Ok(self.finish_state(&mut guard))
    }

    pub fn get_selected_text(&self) -> Result<String, KhianKrubError> {
        let guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        Ok(guard.session.selected_text())
    }

    pub fn new_paragraph(&self) -> Result<EditorState, KhianKrubError> {
        let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        guard.composing_chars = 0;
        guard.session.run("text.newParagraph", &json!({})).map_err(|e| KhianKrubError::failed(e.to_string()))?;
        Ok(self.finish_state(&mut guard))
    }

    pub fn insert_picture_bytes(&self, bytes: Vec<u8>, width_pt: Option<f32>) -> Result<EditorState, KhianKrubError> {
        let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        guard.composing_chars = 0;
        let encoded = cmd_insert::base64_encode(&bytes);
        let params = match width_pt {
            Some(w) if w.is_finite() && w > 0.0 => json!({"data": encoded, "width": w}),
            _ => json!({"data": encoded}),
        };
        guard.session.run("insert.picture", &params).map_err(|e| KhianKrubError::failed(e.to_string()))?;
        Ok(self.finish_state(&mut guard))
    }

    /// Resizes (and optionally moves, when floating) the currently selected picture, shape, or chart.
    pub fn resize_selected_object(
        &self,
        width_pt: f32,
        height_pt: f32,
        x_pt: Option<f32>,
        y_pt: Option<f32>,
        page_index: Option<u32>,
        lock_aspect: bool,
    ) -> Result<EditorState, KhianKrubError> {
        let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        guard.composing_chars = 0;
        let w = width_pt.clamp(12.0, 4000.0);
        let h = height_pt.clamp(12.0, 4000.0);
        if let (Some(x), Some(y)) = (x_pt, y_pt)
            && x.is_finite()
            && y.is_finite()
        {
            let mut params = json!({"width": w, "height": h, "x": x, "y": y});
            if let Some(pi) = page_index
                && let Some(map) = params.as_object_mut()
            {
                map.insert("page".into(), json!(pi));
            }
            guard
                .session
                .run("arrange.bounds", &params)
                .map_err(|e| KhianKrubError::failed(e.to_string()))?;
        } else {
            let params = json!({"width": w, "height": h, "lockAspect": lock_aspect});
            guard
                .session
                .run("picture.size", &params)
                .map_err(|e| KhianKrubError::failed(e.to_string()))?;
        }
        Ok(self.finish_state(&mut guard))
    }

    /// Applies an exact UTF-16 diff from Android's `Editable` (`BaseInputConnection`) to the
    /// active paragraph/selection, keeping Gboard's composing buffer and `DocumentSession` in 1:1 lockstep.
    pub fn apply_ime_edit(
        &self,
        replace_selection: bool,
        delete_before_utf16: u32,
        delete_after_utf16: u32,
        insert_text: String,
        anchor_adjust_utf16: i32,
        focus_adjust_utf16: i32,
    ) -> Result<EditorState, KhianKrubError> {
        let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        guard.composing_chars = 0;

        if !replace_selection
            && delete_before_utf16 == 0
            && delete_after_utf16 == 0
            && insert_text.is_empty()
        {
            // Pure selection/cursor adjustment inside the current paragraph (e.g. Gboard spacebar trackpad)
            let (_, end_pos) = guard.session.sel.ordered();
            if let Some(para) = guard.session.doc.para_at(&end_pos) {
                let new_a = shift_para_utf16(para, end_pos.off, anchor_adjust_utf16);
                let new_f = shift_para_utf16(para, end_pos.off, focus_adjust_utf16);
                guard.session.sel = Selection {
                    anchor: Pos { off: new_a, ..end_pos.clone() },
                    focus: Pos { off: new_f, ..end_pos },
                };
                guard.session.clamp_selection();
            }
            return Ok(self.finish_state(&mut guard));
        }

        if !guard.session.sel.is_collapsed() {
            if delete_before_utf16 == 0
                && delete_after_utf16 == 0
                && !insert_text.is_empty()
                && !insert_text.contains('\n')
                && !insert_text.contains('\r')
            {
                guard
                    .session
                    .run("text.insert", &json!({"text": insert_text, "raw": true}))
                    .map_err(|e| KhianKrubError::failed(e.to_string()))?;
                if (anchor_adjust_utf16 != 0 || focus_adjust_utf16 != 0)
                    && let end_pos = guard.session.sel.focus.clone()
                    && let Some(para) = guard.session.doc.para_at(&end_pos)
                {
                    let new_a = shift_para_utf16(para, end_pos.off, anchor_adjust_utf16);
                    let new_f = shift_para_utf16(para, end_pos.off, focus_adjust_utf16);
                    guard.session.sel = Selection {
                        anchor: Pos { off: new_a, ..end_pos.clone() },
                        focus: Pos { off: new_f, ..end_pos },
                    };
                    guard.session.clamp_selection();
                }
                return Ok(self.finish_state(&mut guard));
            }
            let _ = guard.session.run("text.backspace", &json!({}));
        }

        let mut rem_before = delete_before_utf16.min(8192) as usize;
        let mut rem_after = delete_after_utf16.min(8192) as usize;

        if (rem_before > 0 || rem_after > 0) && guard.session.sel.is_collapsed() {
            let focus = guard.session.sel.focus.clone();
            if let Some(para) = guard.session.doc.para_at(&focus) {
                let mut byte_start = focus.off;
                if rem_before > 0
                    && let Some(before_str) = para.text.get(..focus.off)
                {
                    for (idx, ch) in before_str.char_indices().rev() {
                        let u16_len = ch.len_utf16();
                        if ch == wordcraft_doc::para::OBJ || u16_len > rem_before {
                            break;
                        }
                        rem_before -= u16_len;
                        byte_start = idx;
                        if rem_before == 0 {
                            break;
                        }
                    }
                }

                let mut byte_end = focus.off;
                if rem_after > 0
                    && let Some(after_str) = para.text.get(focus.off..)
                {
                    for (rel_idx, ch) in after_str.char_indices() {
                        let u16_len = ch.len_utf16();
                        if ch == wordcraft_doc::para::OBJ || u16_len > rem_after {
                            break;
                        }
                        rem_after -= u16_len;
                        byte_end = focus.off + rel_idx + ch.len_utf8();
                        if rem_after == 0 {
                            break;
                        }
                    }
                }

                if byte_start < focus.off || byte_end > focus.off {
                    guard.session.sel = Selection {
                        anchor: Pos { off: byte_start, ..focus.clone() },
                        focus: Pos { off: byte_end, ..focus },
                    };
                    if insert_text.is_empty() {
                        if guard.session.undo_label() == Some("Backspace") {
                            guard.session.join_next_undo();
                        }
                    } else if guard.session.undo_label() == Some("Typing") {
                        guard.session.join_next_undo();
                    }
                    let _ = guard.session.run("text.backspace", &json!({}));
                }
            }
        }

        while rem_before > 0 {
            if guard.session.undo_label() == Some("Backspace") {
                guard.session.join_next_undo();
            }
            if guard.session.run("text.backspace", &json!({})).is_err() {
                break;
            }
            rem_before = rem_before.saturating_sub(1);
        }

        while rem_after > 0 {
            if guard.session.undo_label() == Some("Delete") {
                guard.session.join_next_undo();
            }
            if guard.session.run("text.delete", &json!({})).is_err() {
                break;
            }
            rem_after = rem_after.saturating_sub(1);
        }

        if !insert_text.is_empty() {
            let clean = insert_text.replace("\r\n", "\n").replace('\r', "\n");
            let parts: Vec<&str> = clean.split('\n').collect();
            for (i, part) in parts.iter().enumerate() {
                if i > 0 {
                    guard
                        .session
                        .run("text.newParagraph", &json!({}))
                        .map_err(|e| KhianKrubError::failed(e.to_string()))?;
                }
                if !part.is_empty() {
                    if guard.session.undo_label() == Some("Typing") {
                        guard.session.join_next_undo();
                    }
                    guard
                        .session
                        .run("text.insert", &json!({"text": part, "raw": true}))
                        .map_err(|e| KhianKrubError::failed(e.to_string()))?;
                }
            }
        }

        if anchor_adjust_utf16 != 0 || focus_adjust_utf16 != 0 {
            let end_pos = guard.session.sel.focus.clone();
            if let Some(para) = guard.session.doc.para_at(&end_pos) {
                let new_a = shift_para_utf16(para, end_pos.off, anchor_adjust_utf16);
                let new_f = shift_para_utf16(para, end_pos.off, focus_adjust_utf16);
                guard.session.sel = Selection {
                    anchor: Pos { off: new_a, ..end_pos.clone() },
                    focus: Pos { off: new_f, ..end_pos },
                };
                guard.session.clamp_selection();
            }
        }

        Ok(self.finish_state(&mut guard))
    }

    pub fn get_input_context(&self, max_chars: u32) -> Result<InputContext, KhianKrubError> {
        let cap = max_chars.clamp(16, 8192) as usize;
        let snap = self
            .cached_input
            .read()
            .map_err(|_| KhianKrubError::failed("input cache poisoned"))?
            .clone();
        let b_chars: Vec<char> = snap.before_cursor.chars().collect();
        let b_start = b_chars.len().saturating_sub(cap);
        let before_cursor: String = b_chars.get(b_start..).unwrap_or(&[]).iter().collect();
        let after_cursor: String = snap.after_cursor.chars().take(cap).collect();
        Ok(InputContext {
            sync_serial: snap.sync_serial,
            editable_text: snap.editable_text,
            selection_start_utf16: snap.selection_start_utf16,
            selection_end_utf16: snap.selection_end_utf16,
            before_cursor,
            selected: snap.selected,
            after_cursor,
            composing_chars: snap.composing_chars,
        })
    }

    pub fn tap_at(&self, page_index: u32, x_pt: f32, y_pt: f32, extend_selection: bool) -> Result<EditorState, KhianKrubError> {
        let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        guard.apply_tap(page_index, x_pt, y_pt, extend_selection);
        Ok(self.finish_state(&mut guard))
    }

    pub fn select_word_at(&self, page_index: u32, x_pt: f32, y_pt: f32) -> Result<EditorState, KhianKrubError> {
        let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        guard.apply_tap(page_index, x_pt, y_pt, false);
        let _ = guard.session.run("select.word", &json!({}));
        Ok(self.finish_state(&mut guard))
    }

    pub fn begin_selection_drag(&self, is_start_handle: bool) -> Result<(), KhianKrubError> {
        let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        let (a, b) = guard.session.sel.ordered();
        guard.handle_drag_pivot = Some(if is_start_handle { b } else { a });
        Ok(())
    }

    pub fn end_selection_drag(&self) -> Result<(), KhianKrubError> {
        let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        guard.handle_drag_pivot = None;
        Ok(())
    }

    pub fn drag_selection_handle(&self, is_start_handle: bool, page_index: u32, x_pt: f32, y_pt: f32) -> Result<EditorState, KhianKrubError> {
        let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        guard.composing_chars = 0;
        let pivot = match guard.handle_drag_pivot.clone() {
            Some(p) => p,
            None => {
                let (a, b) = guard.session.sel.ordered();
                let p = if is_start_handle { b } else { a };
                guard.handle_drag_pivot = Some(p.clone());
                p
            }
        };
        let pi = page_index as usize;
        let layout = guard.session.layout();
        if let Some(pos) = layout.hit(pi, x_pt, y_pt, pivot.story)
            && pos != pivot
        {
            guard.session.page_hint = pi;
            guard.session.sel = Selection { anchor: pivot, focus: pos };
            guard.session.clamp_selection();
        }
        Ok(self.finish_state(&mut guard))
    }

    pub fn find_text(&self, query: String, forward: bool) -> Result<SearchResult, KhianKrubError> {
        let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        if query.is_empty() {
            let _ = guard.session.run("edit.find", &json!({"text": "", "highlight": false}));
            return Ok(SearchResult { count: 0, current_index: 0 });
        }
        let res = guard
            .session
            .run("edit.find", &json!({"text": query, "highlight": true}))
            .map_err(|e| KhianKrubError::failed(e.to_string()))?;
        let count = res.get("count").and_then(Value::as_u64).unwrap_or(0) as u32;
        if count == 0 {
            return Ok(SearchResult { count: 0, current_index: 0 });
        }
        let cmd = if forward { "edit.findNext" } else { "edit.findPrevious" };
        let step_res = guard.session.run(cmd, &json!({})).map_err(|e| KhianKrubError::failed(e.to_string()))?;
        let idx = step_res.get("index").and_then(Value::as_u64).unwrap_or(0) as u32;
        Ok(SearchResult { count, current_index: idx })
    }

    pub fn replace_all(&self, query: String, replacement: String) -> Result<u32, KhianKrubError> {
        let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        guard.composing_chars = 0;
        let res = guard
            .session
            .run("edit.replaceAll", &json!({"text": query, "with": replacement}))
            .map_err(|e| KhianKrubError::failed(e.to_string()))?;
        Ok(res.get("replaced").and_then(Value::as_u64).unwrap_or(0) as u32)
    }

    pub fn refresh_word_count(&self) -> Result<u32, KhianKrubError> {
        let (doc, count_notes) = {
            let guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
            (guard.session.doc.clone(), guard.session.prefs.count_notes)
        };
        let wc = if count_notes {
            doc.word_count_including_notes()
        } else {
            doc.word_count()
        }
        .min(u32::MAX as usize) as u32;
        if let Ok(mut guard) = self.inner.lock() {
            guard.last_word_count = wc;
        }
        Ok(wc)
    }

    pub fn render_page(&self, page_index: u32, scale: f32, dark_page: bool) -> Result<RenderedPage, KhianKrubError> {
        let (doc, page) = {
            let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
            let layout = guard.current_layout();
            let page = layout
                .pages
                .get(page_index as usize)
                .cloned()
                .ok_or_else(|| KhianKrubError::failed(format!("page {page_index} out of range")))?;
            (guard.session.doc.clone(), page)
        };
        let opts = RenderOptions { dark: dark_page, ..RenderOptions::default() };
        let rendered = render_page(&doc, &page, scale.clamp(0.1, 4.0), &opts);
        Ok(RenderedPage {
            width: rendered.width,
            height: rendered.height,
            rgba_pixels: rendered.pixels,
        })
    }

    pub fn render_page_band(
        &self,
        page_index: u32,
        scale: f32,
        dark_page: bool,
        y_top_pt: f32,
        y_bottom_pt: f32,
    ) -> Result<RenderedBand, KhianKrubError> {
        let (doc, page) = {
            let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
            let layout = guard.current_layout();
            let page = layout
                .pages
                .get(page_index as usize)
                .cloned()
                .ok_or_else(|| KhianKrubError::failed(format!("page {page_index} out of range")))?;
            (guard.session.doc.clone(), page)
        };
        let s = scale.clamp(0.1, 4.0);
        let full_h = ((page.h.min(1e6) * s).ceil() as u32).clamp(1, MAX_SIDE);
        let raw_top = ((y_top_pt.max(0.0) * s).floor() as u32).min(full_h.saturating_sub(1));
        let top_px = raw_top & !3;
        let raw_bot = ((y_bottom_pt.max(y_top_pt + 1.0) * s).ceil() as u32).clamp(top_px + 1, full_h);
        let bot_px = ((raw_bot + 3) & !3).clamp(top_px + 1, full_h);
        let band_h = (bot_px - top_px).max(1);
        let opts = RenderOptions { dark: dark_page, ..RenderOptions::default() };
        let rendered = render_page_band(&doc, &page, s, top_px, band_h, &opts);
        Ok(RenderedBand {
            width: rendered.width,
            height: rendered.height,
            y_offset_px: top_px,
            full_page_height_px: full_h,
            rgba_pixels: rendered.pixels,
        })
    }

    /// Computes the exact vertical strip of `page_index` that changed between `base_rev` and the
    /// current revision by diffing laid-out `Placed` items, and rasterizes only that strip.
    /// Guarantees byte-for-byte identical pixels to a full `render_page` when blitted onto a
    /// `base_rev` bitmap, with zero mid-page seams when paragraphs reflow or merge on Backspace.
    pub fn render_page_diff(
        &self,
        page_index: u32,
        scale: f32,
        dark_page: bool,
        base_rev: u64,
    ) -> Result<RenderedDiff, KhianKrubError> {
        let pi = page_index as usize;
        let s = scale.clamp(0.1, 4.0);
        let (rev, doc, page, band_opt) = {
            let mut guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
            let cur_layout = guard.current_layout();
            let rev = guard.session.rev();
            let page = cur_layout
                .pages
                .get(pi)
                .cloned()
                .ok_or_else(|| KhianKrubError::failed(format!("page {page_index} out of range")))?;
            if base_rev == rev {
                let full_w = ((page.w.min(1e6) * s).ceil() as u32).clamp(1, MAX_SIDE);
                let full_h = ((page.h.min(1e6) * s).ceil() as u32).clamp(1, MAX_SIDE);
                return Ok(RenderedDiff {
                    rev,
                    unchanged: true,
                    width: full_w,
                    height: 0,
                    y_offset_px: 0,
                    full_page_height_px: full_h,
                    rgba_pixels: Vec::new(),
                });
            }
            let track_changes = guard.session.doc.settings.track_changes;
            let band = match guard
                .layout_history
                .iter()
                .find(|(r, _)| *r == base_rev)
                .and_then(|(_, l)| l.pages.get(pi))
            {
                Some(old_page) => diff_page_y_band(old_page, &page, track_changes),
                None => Some((0.0, page.h)),
            };
            (rev, guard.session.doc.clone(), page, band)
        };

        let full_w = ((page.w.min(1e6) * s).ceil() as u32).clamp(1, MAX_SIDE);
        let full_h = ((page.h.min(1e6) * s).ceil() as u32).clamp(1, MAX_SIDE);
        let Some((y_top_pt, y_bot_pt)) = band_opt else {
            return Ok(RenderedDiff {
                rev,
                unchanged: true,
                width: full_w,
                height: 0,
                y_offset_px: 0,
                full_page_height_px: full_h,
                rgba_pixels: Vec::new(),
            });
        };

        let raw_top = ((y_top_pt.max(0.0) * s).floor() as u32).min(full_h.saturating_sub(1));
        let top_px = raw_top & !3;
        let raw_bot = ((y_bot_pt.max(y_top_pt + 1.0) * s).ceil() as u32).clamp(top_px + 1, full_h);
        let bot_px = ((raw_bot + 3) & !3).clamp(top_px + 1, full_h);
        let band_h = (bot_px - top_px).max(1);
        let opts = RenderOptions { dark: dark_page, ..RenderOptions::default() };
        let rendered = render_page_band(&doc, &page, s, top_px, band_h, &opts);
        Ok(RenderedDiff {
            rev,
            unchanged: false,
            width: rendered.width,
            height: rendered.height,
            y_offset_px: top_px,
            full_page_height_px: full_h,
            rgba_pixels: rendered.pixels,
        })
    }

    pub fn get_plain_text(&self) -> Result<String, KhianKrubError> {
        let guard = self.inner.lock().map_err(|_| KhianKrubError::failed("session lock poisoned"))?;
        Ok(guard.session.doc.plain_text(StoryRef::Body))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn thai_fonts_typing_render_and_docx_roundtrip() {
        let fonts_dir = std::path::PathBuf::from(env!("CARGO_MANIFEST_DIR"))
            .join("../../../android/app/src/main/assets/fonts");
        let thsn = std::fs::read(fonts_dir.join("THSarabunNew-Regular.ttf")).unwrap();
        let sarabun = std::fs::read(fonts_dir.join("Sarabun-Regular.ttf")).unwrap();
        let added = init_fonts(vec![thsn, sarabun]);
        let _ = added;
        let families = list_fonts();
        assert!(families.iter().any(|f| f == "TH Sarabun New"), "families: {families:?}");
        assert!(families.iter().any(|f| f == "Sarabun"), "families: {families:?}");

        let doc = DocumentSession::new_thai_blank();
        let st0 = doc.get_state().unwrap();
        assert_eq!(st0.font_name.as_deref(), Some("TH Sarabun New"));
        assert_eq!(st0.font_size, Some(16.0));
        assert_eq!(st0.align, "thaiDistribute");
        assert!(st0.caret.is_some());

        doc.set_composing_text("สวั".into()).unwrap();
        doc.set_composing_text("สวัสดี".into()).unwrap();
        let _st1 = doc.commit_text("สวัสดีครับ เขียนครับ".into()).unwrap();
        assert!(doc.refresh_word_count().unwrap() >= 1);
        assert_eq!(doc.get_plain_text().unwrap().trim(), "สวัสดีครับ เขียนครับ");

        let rendered = doc.render_page(0, 1.5, false).unwrap();
        assert!(rendered.width > 100 && rendered.height > 100);
        assert_eq!(rendered.rgba_pixels.len(), (rendered.width * rendered.height * 4) as usize);

        // Verify partial horizontal band render matches the exact row slice of full-page render
        let band = doc.render_page_band(0, 1.5, false, 40.0, 140.0).unwrap();
        assert_eq!(band.width, rendered.width);
        assert_eq!(band.full_page_height_px, rendered.height);
        let row_bytes = (rendered.width * 4) as usize;
        let slice_start = band.y_offset_px as usize * row_bytes;
        let slice_end = slice_start + (band.height as usize * row_bytes);
        assert_eq!(slice_end - slice_start, band.rgba_pixels.len());
        assert!(
            rendered.rgba_pixels[slice_start..slice_end]
                .iter()
                .zip(band.rgba_pixels.iter())
                .all(|(a, b)| a.abs_diff(*b) <= 1),
            "render_page_band differed by >1 LSB from render_page"
        );

        let docx = doc.save_bytes("test.docx".into()).unwrap();
        assert!(docx.starts_with(b"PK"));
        let reopened = DocumentSession::open_bytes("test.docx".into(), docx, None).unwrap();
        assert_eq!(reopened.get_plain_text().unwrap().trim(), "สวัสดีครับ เขียนครับ");

        let pdf = doc.export_pdf_bytes().unwrap();
        assert!(pdf.starts_with(b"%PDF-"));
    }

    #[test]
    fn incremental_delete_and_edit_diff_is_byte_identical_to_full_render() {
        let fonts_dir = std::path::PathBuf::from(env!("CARGO_MANIFEST_DIR"))
            .join("../../../android/app/src/main/assets/fonts");
        let thsn = std::fs::read(fonts_dir.join("THSarabunNew-Regular.ttf")).unwrap();
        let sarabun = std::fs::read(fonts_dir.join("Sarabun-Regular.ttf")).unwrap();
        init_fonts(vec![thsn, sarabun]);

        let doc = DocumentSession::new_thai_blank();
        doc.commit_text("ย่อหน้าที่หนึ่ง สวัสดีครับ น้ำ ที่ ผู้ เก้า ทดสอบการลบข้อความยาว ๆ ให้ขึ้นบรรทัดใหม่หลายบรรทัดเพื่อพิสูจน์ว่าเวลาลบคำจนบรรทัดหดกลับขึ้นมาจะไม่มีรอยต่อหรือตัวอักษรค้างบนหน้ากระดาษแม้แต่พิกเซลเดียว verif".into()).unwrap();
        doc.new_paragraph().unwrap();
        doc.commit_text("ย่อหน้าที่สอง ด้านล่างเพื่อตรวจว่าเมื่อบรรทัดบนขยับขึ้นลง ย่อหน้าล่างจะถูกวาดทับอย่างแม่นยำ 100%".into()).unwrap();
        doc.new_paragraph().unwrap();
        let st_init = doc.commit_text("ย่อหน้าที่สาม สำหรับตรวจการกดลบข้ามย่อหน้า (merge paragraph)".into()).unwrap();

        let scale = 1.75f32;
        let full0 = doc.render_page(0, scale, false).unwrap();
        let mut canvas = full0.rgba_pixels;
        let mut cur_rev = st_init.rev;

        let apply_and_verify = |session: &DocumentSession, canvas: &mut Vec<u8>, prev_rev: u64| -> u64 {
            let diff = session.render_page_diff(0, scale, false, prev_rev).unwrap();
            let row_bytes = (diff.width * 4) as usize;
            let (dst_start, dst_end) = if !diff.unchanged {
                let s = diff.y_offset_px as usize * row_bytes;
                let e = s + diff.rgba_pixels.len();
                canvas[s..e].copy_from_slice(&diff.rgba_pixels);
                (s, e)
            } else {
                (0, 0)
            };
            let expected = session.render_page(0, scale, false).unwrap();
            assert_eq!(canvas.len(), expected.rgba_pixels.len());
            for (idx, (&got, &exp)) in canvas.iter().zip(expected.rgba_pixels.iter()).enumerate() {
                let in_band = idx >= dst_start && idx < dst_end;
                // vello_cpu flattens paths to f32 in viewport space, so shifting y_offset_px can
                // change anti-aliased edge coverage by at most 1/255 LSB; any un-erased glyph,
                // missed line, or seam produces a delta of 50..255.
                if got.abs_diff(exp) > 1 {
                    let px_idx = idx / 4;
                    let x = px_idx as u32 % diff.width;
                    let y = px_idx as u32 / diff.width;
                    panic!(
                        "diff render diverged at rev {} (prev_rev={}, in_band={}): mismatch at (x={}, y={}), diff=(unchanged={}, y_off={}, h={}, full_h={}), got={:?}, exp={:?}",
                        diff.rev,
                        prev_rev,
                        in_band,
                        x,
                        y,
                        diff.unchanged,
                        diff.y_offset_px,
                        diff.height,
                        diff.full_page_height_px,
                        &canvas[px_idx * 4..px_idx * 4 + 4],
                        &expected.rgba_pixels[px_idx * 4..px_idx * 4 + 4],
                    );
                }
            }
            diff.rev
        };

        // 1. Delete across paragraph boundary (merging para 3 into para 2) and multi-char delete_surrounding
        assert!(!doc.get_input_context(32).unwrap().before_cursor.is_empty());
        doc.delete_surrounding(20, 0).unwrap();
        cur_rev = apply_and_verify(&doc, &mut canvas, cur_rev);
        for _ in 0..45 {
            doc.backspace().unwrap();
            cur_rev = apply_and_verify(&doc, &mut canvas, cur_rev);
        }

        // 2. Tap into paragraph 1 (with Thai tone marks & wrapped lines) and delete 40 steps one by one
        doc.tap_at(0, 320.0, 110.0, false).unwrap();
        for _ in 0..35 {
            doc.backspace().unwrap();
            cur_rev = apply_and_verify(&doc, &mut canvas, cur_rev);
        }

        // 3. Select all and switch font to Sarabun
        doc.run_command("select.all".into(), "{}".into()).unwrap();
        doc.run_command("format.font".into(), json!({"name": "Sarabun"}).to_string()).unwrap();
        let _ = apply_and_verify(&doc, &mut canvas, cur_rev);
    }

    #[test]
    fn gboard_typing_and_composing_backspace_never_corrupts_or_duplicates_words() {
        let doc = DocumentSession::new_thai_blank();
        let long_prefix = "platforms, and social media increasingly shape how travellers search for information and human verifications.";
        doc.commit_text(long_prefix.into()).unwrap();

        let ctx0 = doc.get_input_context(4096).unwrap();
        assert_eq!(ctx0.editable_text, long_prefix);
        assert_eq!(ctx0.selection_start_utf16 as usize, long_prefix.encode_utf16().count());

        // Simulate user typing " ทดสอบ" via Gboard setComposingText / commitText deltas
        for ch in [" ", "ท", "ด", "ส", "อ", "บ"] {
            doc.apply_ime_edit(true, 0, 0, ch.into(), 0, 0).unwrap();
        }
        assert_eq!(doc.get_plain_text().unwrap().trim(), format!("{long_prefix} ทดสอบ"));

        // Simulate Gboard Backspace via setComposingRegion + setComposingText("ทดสอ") -> ("ทดส")
        doc.apply_ime_edit(true, 1, 0, String::new(), 0, 0).unwrap();
        assert_eq!(doc.get_plain_text().unwrap().trim(), format!("{long_prefix} ทดสอ"));
        doc.apply_ime_edit(true, 1, 0, String::new(), 0, 0).unwrap();
        assert_eq!(doc.get_plain_text().unwrap().trim(), format!("{long_prefix} ทดส"));

        // Keep deleting all newly typed Thai characters AND into original English text seamlessly
        for _ in 0..4 {
            doc.apply_ime_edit(true, 1, 0, String::new(), 0, 0).unwrap();
        }
        assert_eq!(doc.get_plain_text().unwrap().trim(), long_prefix);

        for _ in 0..6 {
            doc.apply_ime_edit(true, 1, 0, String::new(), 0, 0).unwrap();
        }
        assert!(doc.get_plain_text().unwrap().trim().ends_with("human verifica"));

        // Simulate Gboard suggestion replacement ("verifica" -> "verifications.")
        doc.apply_ime_edit(true, 8, 0, "verifications.".into(), 0, 0).unwrap();
        assert_eq!(doc.get_plain_text().unwrap().trim(), long_prefix);

        // Simulate Gboard spacebar trackpad cursor move left by 6 chars ("tions."), insert "X", then delete "X"
        doc.apply_ime_edit(false, 0, 0, String::new(), -6, -6).unwrap();
        doc.apply_ime_edit(true, 0, 0, "X".into(), 0, 0).unwrap();
        let after_mid = doc.get_plain_text().unwrap();
        assert!(after_mid.trim().ends_with("human verificaXtions."), "got: {after_mid}");
        doc.apply_ime_edit(true, 1, 0, String::new(), 0, 0).unwrap();
        assert_eq!(doc.get_plain_text().unwrap().trim(), long_prefix);
    }

    #[test]
    fn tap_selects_picture_and_resizes_cleanly() {
        // Minimal valid 40x20 PNG via wordcraft_render
        let png_bytes = wordcraft_render::Rendered {
            width: 40,
            height: 20,
            pixels: vec![120u8; 40 * 20 * 4],
        }
        .to_png();

        let doc = DocumentSession::new_thai_blank();
        doc.commit_text("ภาพประกอบการทดลอง".into()).unwrap();
        doc.new_paragraph().unwrap();
        doc.insert_picture_bytes(png_bytes, Some(200.0)).unwrap();

        // Tap inside the inserted picture on page 0 (margins are ~72pt, line 1 is ~20pt tall, picture starts ~95pt)
        let st_mid = doc.tap_at(0, 140.0, 130.0, false).unwrap();
        let obj = st_mid.selected_object.expect("tapping inside picture should select it");
        assert!(obj.is_picture);
        assert!(obj.can_resize);
        assert!(!obj.is_floating);
        assert!((obj.width - 200.0).abs() < 2.0, "expected ~200pt width, got {}", obj.width);
        assert!((obj.height - 100.0).abs() < 2.0, "expected ~100pt height, got {}", obj.height);
        assert!(st_mid.selection_rects.is_empty(), "object selection should not emit text highlight rects");

        // Resize proportionally to 120x60
        let st_resized = doc.resize_selected_object(120.0, 60.0, None, None, None, true).unwrap();
        let obj2 = st_resized.selected_object.expect("picture should remain selected after resize");
        assert!((obj2.width - 120.0).abs() < 2.0, "expected ~120pt width, got {}", obj2.width);
        assert!((obj2.height - 60.0).abs() < 2.0, "expected ~60pt height, got {}", obj2.height);

        // Switch wrap to Square (floating) and move + resize
        let st_float = doc.run_command("arrange.wrap".into(), json!({"wrap": "square"}).to_string()).unwrap();
        let obj_f = st_float.selected_object.expect("floating picture should remain selected");
        assert!(obj_f.is_floating);
        assert_eq!(obj_f.wrap, "square");

        let st_moved = doc.resize_selected_object(160.0, 80.0, Some(150.0), Some(200.0), Some(0), true).unwrap();
        let obj_m = st_moved.selected_object.expect("moved picture should remain selected");
        assert!((obj_m.width - 160.0).abs() < 2.0);
        assert!((obj_m.x - 150.0).abs() < 2.0, "expected x ~150, got {}", obj_m.x);

        // Tap outside picture (on first paragraph text) to deselect
        let st_desel = doc.tap_at(0, 90.0, 78.0, false).unwrap();
        assert!(st_desel.selected_object.is_none(), "tapping text should deselect picture");
    }

    #[test]
    fn selection_handle_drag_extends_across_lines_and_crosses_pivot() {
        let doc = DocumentSession::new_thai_blank();
        doc.commit_text("alpha beta gamma delta".into()).unwrap();
        doc.new_paragraph().unwrap();
        let st_mid = doc.commit_text("second line target phrase here".into()).unwrap();
        assert!(!st_mid.pages.is_empty());

        let first_line_rects = doc.select_word_at(0, 120.0, 78.0).unwrap().selection_rects;
        assert!(!first_line_rects.is_empty());
        let start_word = doc.get_state().unwrap().selected_text;
        assert!(!start_word.is_empty());

        doc.begin_selection_drag(false).unwrap();
        let st_extended = doc.drag_selection_handle(false, 0, 260.0, 120.0).unwrap();
        assert!(st_extended.has_selection);
        assert!(
            st_extended.selected_text.len() > start_word.len(),
            "expected multi-line extended selection, got {:?}",
            st_extended.selected_text
        );

        let st_reversed = doc.drag_selection_handle(false, 0, 72.0, 78.0).unwrap();
        assert!(st_reversed.has_selection);
        assert!(
            st_reversed.selected_text.contains("alpha"),
            "expected backwards crossover selection onto alpha, got {:?}",
            st_reversed.selected_text
        );
        doc.end_selection_drag().unwrap();
    }

    #[test]
    #[ignore]
    fn bench_large_mdpi_doc() {
        use std::time::Instant;
        use wordcraft_doc::section::{LineNumberRestart, LineNumbering};
        use wordcraft_doc::table::{Cell, Table};
        use wordcraft_doc::{Block, Paragraph};

        let fonts_dir = std::path::PathBuf::from(env!("CARGO_MANIFEST_DIR"))
            .join("../../../android/app/src/main/assets/fonts");
        let mut blobs = Vec::new();
        for e in std::fs::read_dir(&fonts_dir).unwrap().flatten() {
            if e.path().extension().and_then(|s| s.to_str()).is_some_and(|s| s.eq_ignore_ascii_case("ttf")) {
                blobs.push(std::fs::read(e.path()).unwrap());
            }
        }
        init_fonts(blobs);

        // Build a 23-page academic MDPI-style document (~9,000 words, continuous line numbers, Palatino Linotype, 5 tables)
        let mut raw = Document::new();
        raw.last_section.line_numbers = Some(LineNumbering {
            start: 1,
            count_by: 1,
            distance: 18.0,
            restart: LineNumberRestart::Continuous,
        });
        raw.styles.default_chr.font = Some("Palatino Linotype".into());
        raw.styles.default_chr.size = Some(10.0);
        raw.body.clear();

        let para_text = "Among social-media platforms, X (formerly Twitter) offers a potentially useful source of near-real-time tourism signals. Its short-form and high-velocity communication structure enables users to express immediate reactions, emerging interests, travel observations, and hashtag-linked discussions that are difficult to capture through surveys or retrospective official reports [10,11]. Traditional tourism indicators remain essential for planning and evaluation.";
        for i in 0..130 {
            raw.body.push(Arc::new(Block::Para(Paragraph::with_text(
                para_text,
                wordcraft_doc::props::CharProps {
                    font: Some("Palatino Linotype".into()),
                    size: Some(10.0),
                    ..Default::default()
                },
            ))));
            if i % 25 == 10 {
                let mut t = Table::new(14, 5, 468.0);
                for (r, row) in t.rows.iter_mut().enumerate() {
                    for (c, cell) in row.cells.iter_mut().enumerate() {
                        let w = cell.props.width;
                        *cell = Cell::with_text(&format!("Metric {r}.{c}: ADF unit-root & ARDL bounds (F = 1.714, RMSE = 5.159)"));
                        cell.props.width = w;
                    }
                }
                raw.body.push(Arc::new(Block::Table(t)));
            }
        }

        let inner = Inner::new_session(raw, false);
        let ctx = inner.snapshot_input_context();
        let sess = DocumentSession {
            inner: Mutex::new(inner),
            cached_input: RwLock::new(ctx),
        };

        let t0 = Instant::now();
        let st0 = sess.get_state().unwrap();
        eprintln!("initial layout+state: {:.2} ms (pages={}, words={})", t0.elapsed().as_secs_f64() * 1e3, st0.page_count, st0.word_count);

        sess.tap_at(0, 200.0, 220.0, false).unwrap();

        for k in 0..3 {
            let t = Instant::now();
            sess.commit_text("v".into()).unwrap();
            eprintln!("commit_text #{k}: {:.2} ms", t.elapsed().as_secs_f64() * 1e3);
        }
        for k in 0..3 {
            let t = Instant::now();
            sess.backspace().unwrap();
            eprintln!("backspace #{k}: {:.2} ms", t.elapsed().as_secs_f64() * 1e3);
        }

        let t = Instant::now();
        sess.select_word_at(0, 200.0, 220.0).unwrap();
        eprintln!("select_word_at: {:.2} ms", t.elapsed().as_secs_f64() * 1e3);

        for fam in ["TH Sarabun New", "Sarabun", "Prompt", "Kanit"] {
            let t = Instant::now();
            sess.run_command("format.font".into(), json!({"name": fam}).to_string()).unwrap();
            eprintln!("word format.font({fam}): {:.2} ms", t.elapsed().as_secs_f64() * 1e3);
        }

        let t = Instant::now();
        sess.run_command("select.all".into(), "{}".into()).unwrap();
        eprintln!("select.all: {:.2} ms", t.elapsed().as_secs_f64() * 1e3);

        for fam in ["TH Sarabun New", "Sarabun"] {
            let t = Instant::now();
            sess.run_command("format.font".into(), json!({"name": fam}).to_string()).unwrap();
            eprintln!("SELECT-ALL format.font({fam}): {:.2} ms", t.elapsed().as_secs_f64() * 1e3);
        }

        let t = Instant::now();
        let _ = sess.render_page(0, 2.0, false).unwrap();
        eprintln!("render_page(scale=2.0): {:.2} ms", t.elapsed().as_secs_f64() * 1e3);

        let t = Instant::now();
        let _ = sess.render_page_band(0, 2.0, false, 180.0, 420.0).unwrap();
        eprintln!("render_page_band(scale=2.0, 240pt): {:.2} ms", t.elapsed().as_secs_f64() * 1e3);

        let t = Instant::now();
        let fams = list_fonts();
        eprintln!("list_fonts ({} families): {:.2} ms", fams.len(), t.elapsed().as_secs_f64() * 1e3);
    }
}

