use apex_addon_engine::AddonClient;
use apex_core::{AddonDescriptor, MetaItem, StreamItem};
use eframe::egui::{self, Color32, RichText, Vec2};
use tokio::runtime::Runtime;

const PURPLE: Color32 = Color32::from_rgb(139, 119, 255);
const PANEL: Color32 = Color32::from_rgb(23, 25, 43);
const MUTED: Color32 = Color32::from_rgb(151, 157, 184);

struct ApexDesktop {
    runtime: Runtime,
    client: AddonClient,
    addons: Vec<AddonDescriptor>,
    addon_url: String,
    status: String,
    active_tab: usize,
    search: String,
    movies: Vec<MetaItem>,
    series: Vec<MetaItem>,
    selected: Option<MetaItem>,
    continue_title: Option<MetaItem>,
    streams: Vec<StreamItem>,
    stream_status: String,
    loading: bool,
}
impl Default for ApexDesktop {
    fn default() -> Self {
        let runtime = Runtime::new().expect("Tokio runtime");
        let client = AddonClient::default();
        let mut app = Self {
            runtime, client, addons: Vec::new(), addon_url: String::new(),
            status: "Loading catalogs from your add-ons…".into(), active_tab: 0,
            search: String::new(), movies: Vec::new(), series: Vec::new(),
            selected: None, continue_title: None, streams: Vec::new(), stream_status: String::new(), loading: true,
        };
        app.install_recommended();
        app.refresh_catalogs();
        app
    }
}
impl ApexDesktop {
    fn install_recommended(&mut self) {
        let presets = [
            "https://v3-cinemeta.strem.io/manifest.json",
            "https://watchhub.strem.io/manifest.json",
            "https://torrentio.strem.fun/manifest.json",
            "https://opensubtitles-v3.strem.io/manifest.json",
        ];
        for url in presets {
            if self.addons.iter().any(|a| a.manifest_url.as_str() == url) { continue; }
            if let Ok(addon) = self.runtime.block_on(self.client.discover(url)) {
                self.addons.push(addon);
            }
        }
    }
    fn refresh_catalogs(&mut self) {
        self.loading = true;
        self.movies.clear();
        self.series.clear();
        let addons = self.addons.clone();
        for addon in addons {
            for (kind, target) in [("movie", 0), ("series", 1)] {
                let catalogs: Vec<String> = addon.manifest.catalogs.iter()
                    .filter(|c| c.media_type == kind)
                    .map(|c| c.id.clone()).collect();
                for catalog_id in catalogs {
                    if let Ok(response) = self.runtime.block_on(self.client.catalog(&addon, kind, &catalog_id, &[])) {
                        let target_list = if target == 0 { &mut self.movies } else { &mut self.series };
                        target_list.extend(response.metas);
                    }
                }
            }
        }
        self.movies.sort_by(|a,b| a.name.to_lowercase().cmp(&b.name.to_lowercase()));
        self.series.sort_by(|a,b| a.name.to_lowercase().cmp(&b.name.to_lowercase()));
        self.movies.dedup_by(|a,b| a.id == b.id);
        self.series.dedup_by(|a,b| a.id == b.id);
        self.loading = false;
        self.status = format!("Loaded {} movies and {} series.", self.movies.len(), self.series.len());
    }
    fn load_streams(&mut self, item: &MetaItem) {
        self.streams.clear();
        self.stream_status = format!("Checking stream add-ons for {}…", item.name);
        let addons = self.addons.clone();
        let mut found = Vec::new();
        let mut errors = Vec::new();
        for addon in addons {
            match self.runtime.block_on(self.client.streams(&addon, &item.media_type, &item.id)) {
                Ok(response) => found.extend(response.streams),
                Err(error) => errors.push(format!("{}: {}", addon.manifest.name, error)),
            }
        }
        self.streams = found;
        self.stream_status = if self.streams.is_empty() {
            if errors.is_empty() { "No stream add-on returned a source for this title. Install/configure a compatible stream add-on.".into() }
            else { format!("No sources returned. {}", errors.into_iter().take(2).collect::<Vec<_>>().join(" | ")) }
        } else { format!("Found {} stream options.", self.streams.len()) };
    }
    fn install_custom(&mut self) {
        match self.runtime.block_on(self.client.discover(&self.addon_url)) {
            Ok(addon) => {
                if !self.addons.iter().any(|a| a.manifest_url == addon.manifest_url) {
                    self.addons.push(addon);
                    self.addon_url.clear();
                    self.refresh_catalogs();
                } else { self.status = "This add-on is already installed.".into(); }
            }
            Err(error) => self.status = format!("Could not connect add-on: {error}"),
        }
    }
    fn draw_catalog(&mut self, ui: &mut egui::Ui, kind: usize) {
        let items = if kind == 1 { self.movies.clone() } else { self.series.clone() };
        ui.horizontal(|ui| {
            ui.heading(if kind == 1 { "Movies" } else { "Series" });
            ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                if ui.button("↻ Refresh").clicked() { self.refresh_catalogs(); }
            });
        });
        ui.label(RichText::new("Popular titles from your connected community catalogs").color(MUTED));
        ui.add_space(12.0);
        let query = self.search.to_lowercase();
        let filtered: Vec<MetaItem> = items.into_iter().filter(|m| query.is_empty() || m.name.to_lowercase().contains(&query)).collect();
        if self.loading {
            ui.spinner();
            ui.label("Loading catalogs…");
        } else if filtered.is_empty() {
            ui.label(RichText::new("No titles found. Check your internet connection or install Cinemeta in Add-ons.").color(MUTED));
            ui.label(RichText::new(&self.status).small().color(MUTED));
        } else {
            egui::ScrollArea::vertical().auto_shrink([false, false]).show(ui, |ui| {
                let columns = 6;
                egui::Grid::new(if kind == 1 { "movie_grid" } else { "series_grid" })
                    .num_columns(columns).spacing([14.0, 18.0]).show(ui, |ui| {
                    for (index, item) in filtered.iter().enumerate() {
                        ui.vertical(|ui| {
                            let selected = self.selected.as_ref().is_some_and(|s| s.id == item.id);
                            let frame = egui::Frame::group(ui.style()).fill(if selected { Color32::from_rgb(47, 42, 82) } else { PANEL }).inner_margin(6.0);
                            frame.show(ui, |ui| {
                                let poster_size = Vec2::new(116.0, 164.0);
                                let response = if let Some(url) = &item.poster {
                                    ui.add(egui::Image::new(url.as_str()).fit_to_exact_size(poster_size).sense(egui::Sense::click()))
                                } else {
                                    ui.add_sized(poster_size, egui::Button::new(RichText::new(&item.name).color(Color32::WHITE)).fill(Color32::from_rgb(43, 42, 72)))
                                };
                                if response.clicked() { self.selected = Some(item.clone()); self.load_streams(item); }
                            });
                            ui.add_sized([128.0, 34.0], egui::Label::new(RichText::new(&item.name).size(11.0).color(Color32::WHITE)));
                            if let Some(year) = &item.release_info {
                                ui.label(RichText::new(year).size(10.0).color(MUTED));
                            }
                        });
                        if (index + 1) % columns == 0 { ui.end_row(); }
                    }
                });
            });
        }
    }
}
impl eframe::App for ApexDesktop {
    fn update(&mut self, ctx: &egui::Context, _frame: &mut eframe::Frame) {
        egui_extras::install_image_loaders(ctx);
        let mut visuals = egui::Visuals::dark();
        visuals.panel_fill = Color32::from_rgb(11, 12, 24);
        visuals.window_fill = PANEL;
        visuals.extreme_bg_color = Color32::from_rgb(14, 15, 29);
        visuals.widgets.inactive.bg_fill = Color32::from_rgb(29, 31, 53);
        visuals.widgets.hovered.bg_fill = Color32::from_rgb(58, 51, 100);
        visuals.selection.bg_fill = PURPLE;
        ctx.set_visuals(visuals);

        egui::TopBottomPanel::top("topbar").exact_height(64.0).show(ctx, |ui| {
            ui.horizontal_centered(|ui| {
                ui.add_space(14.0);
                ui.heading(RichText::new("◆ APEX").size(24.0).strong().color(Color32::from_rgb(205, 197, 255)));
                ui.add_space(24.0);
                ui.add_sized([350.0, 34.0], egui::TextEdit::singleline(&mut self.search).hint_text("Search movies and series…"));
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    ui.label(RichText::new("●  NO ACCOUNT").small().color(Color32::from_rgb(113, 216, 170)));
                    ui.add_space(16.0);
                });
            });
        });
        egui::SidePanel::left("rail").resizable(false).exact_width(174.0)
            .frame(egui::Frame::side_top_panel(&ctx.style()).fill(Color32::from_rgb(9, 10, 21)).inner_margin(egui::Margin::symmetric(13.0, 18.0)))
            .show(ctx, |ui| {
                ui.add_space(10.0);
                for (index, label) in ["⌂   Home", "▣   Movies", "▤   Series", "✦   Add-ons", "◷   Continue"] .iter().enumerate() {
                    let selected = self.active_tab == index;
                    if ui.add_sized([ui.available_width(), 42.0],
                        egui::Button::new(RichText::new(*label).color(if selected { Color32::WHITE } else { MUTED }))
                            .fill(if selected { Color32::from_rgb(51, 44, 91) } else { Color32::TRANSPARENT })).clicked() {
                        self.active_tab = index;
                    }
                    ui.add_space(5.0);
                }
                ui.with_layout(egui::Layout::bottom_up(egui::Align::Min), |ui| {
                    ui.label(RichText::new("APEX  •  LOCAL LIBRARY").small().color(MUTED));
                });
            });
        let active_tab = self.active_tab;
        egui::CentralPanel::default().frame(egui::Frame::central_panel(&ctx.style()).inner_margin(egui::Margin::symmetric(22.0, 18.0))).show(ctx, |ui| {
            match self.active_tab {
                0 => {
                    ui.label(RichText::new("DISCOVER").small().strong().color(PURPLE));
                    ui.add_space(5.0);
                    ui.heading(RichText::new("A world of stories.").size(30.0));
                    ui.label(RichText::new("Your movies, series and community add-ons in one place.").color(MUTED));
                    ui.add_space(16.0);
                    egui::Frame::group(ui.style()).fill(Color32::from_rgb(34, 32, 67)).inner_margin(22.0).show(ui, |ui| {
                        ui.set_min_height(145.0);
                        ui.heading(RichText::new("Find your next favourite.").size(25.0).color(Color32::WHITE));
                        ui.label(RichText::new("Browse a growing library of films and series.").color(MUTED));
                        ui.horizontal(|ui| {
                            if ui.button("Explore movies  →").clicked() { self.active_tab = 1; }
                            if ui.button("Explore series  →").clicked() { self.active_tab = 2; }
                        });
                    });
                    if let Some(last) = self.continue_title.clone() {
                        ui.add_space(18.0);
                        ui.heading("Continue Watching");
                        ui.horizontal(|ui| {
                            if let Some(poster) = &last.poster { ui.add(egui::Image::new(poster.as_str()).fit_to_exact_size(Vec2::new(68.0, 94.0))); }
                            ui.vertical(|ui| {
                                ui.label(RichText::new(&last.name).strong());
                                if ui.button("Continue  ▶").clicked() { self.selected = Some(last.clone()); self.active_tab = if last.media_type == "series" { 2 } else { 1 }; }
                            });
                        });
                    }
                    ui.add_space(18.0);
                    ui.heading("Your add-ons");
                    ui.label(RichText::new(format!("{} connected sources", self.addons.len())).color(MUTED));
                    if ui.button("Manage add-ons").clicked() { self.active_tab = 3; }
                }
                1 | 2 => self.draw_catalog(ui, active_tab),
                3 => {
                    ui.heading("Add-ons");
                    ui.label(RichText::new("Connect Stremio-compatible catalog and stream providers.").color(MUTED));
                    ui.add_space(12.0);
                    ui.horizontal(|ui| {
                        ui.add_sized([ui.available_width() - 100.0, 34.0], egui::TextEdit::singleline(&mut self.addon_url).hint_text("https://example.com/manifest.json"));
                        if ui.add_enabled(self.addon_url.starts_with("https://"), egui::Button::new("Connect")).clicked() { self.install_custom(); }
                    });
                    ui.add_space(8.0);
                    ui.label(RichText::new(&self.status).color(MUTED));
                    for addon in &self.addons {
                        egui::Frame::group(ui.style()).fill(PANEL).inner_margin(12.0).show(ui, |ui| {
                            ui.label(RichText::new(&addon.manifest.name).strong());
                            ui.label(RichText::new(addon.manifest.description.as_deref().unwrap_or("Community add-on")).small().color(MUTED));
                            ui.label(RichText::new(addon.manifest_url.as_str()).small().color(MUTED));
                        });
                    }
                }
                _ => {
                    ui.heading("Continue Watching");
                    if let Some(last) = self.continue_title.clone() {
                        ui.horizontal(|ui| {
                            if let Some(poster) = &last.poster { ui.add(egui::Image::new(poster).fit_to_exact_size(Vec2::new(92.0, 132.0))); }
                            ui.vertical(|ui| {
                                ui.label(RichText::new(&last.name).strong());
                                if ui.button("Continue  ▶").clicked() { self.selected = Some(last.clone()); self.active_tab = if last.media_type == "series" { 2 } else { 1 }; }
                            });
                        });
                    } else { ui.label(RichText::new("Choose a title to add it to Continue Watching.").color(MUTED)); }
                }
            }
            if let Some(item) = self.selected.clone() {
                ui.add_space(16.0);
                egui::Frame::group(ui.style()).fill(Color32::from_rgb(28, 29, 49)).inner_margin(14.0).show(ui, |ui| {
                    ui.horizontal(|ui| {
                        if let Some(poster) = &item.poster { ui.add(egui::Image::new(poster).fit_to_exact_size(Vec2::new(78.0, 112.0))); }
                        ui.vertical(|ui| {
                            ui.heading(&item.name);
                            if let Some(year) = &item.release_info { ui.label(RichText::new(year).color(MUTED)); }
                            if let Some(rating) = &item.imdb_rating { ui.label(RichText::new(format!("IMDb  {rating}")).color(Color32::from_rgb(235, 197, 102))); }
                            if let Some(desc) = &item.description { ui.label(RichText::new(desc).color(MUTED)); }
                            if ui.button("＋  Continue Watching").clicked() { self.continue_title = Some(item.clone()); }
                            if ui.button("Find streams").clicked() { self.load_streams(&item); }
                            ui.add_space(6.0);
                            ui.label(RichText::new(&self.stream_status).small().color(MUTED));
                            for stream in self.streams.clone() {
                                let label = format!("{} · {}", stream.name.as_deref().unwrap_or("Stream"), stream.title.as_deref().unwrap_or("Available source"));
                                if let Some(url) = stream.url.as_deref().filter(|u| u.starts_with("https://") || u.starts_with("http://")) {
                                    if ui.button(format!("▶  {label}")).clicked() {
                                        if let Err(error) = open::that(url) { self.stream_status = format!("Could not open stream: {error}"); }
                                    }
                                } else if stream.info_hash.is_some() {
                                    ui.label(RichText::new(format!("{label} · Torrent source (P2P playback not supported yet)")).color(Color32::from_rgb(238, 184, 105)));
                                } else if stream.external_url.is_some() || stream.yt_id.is_some() {
                                    ui.label(RichText::new(format!("{label} · External playback not supported")).color(MUTED));
                                }
                            }
                        });
                    });
                });
            }
        });
    }
}
fn main() -> eframe::Result<()> {
    let options = eframe::NativeOptions {
        viewport: egui::ViewportBuilder::default().with_inner_size([1280.0, 800.0]).with_min_inner_size([900.0, 620.0]).with_title("Apex"),
        ..Default::default()
    };
    eframe::run_native("Apex", options, Box::new(|_cc| Ok(Box::new(ApexDesktop::default()))))
}
