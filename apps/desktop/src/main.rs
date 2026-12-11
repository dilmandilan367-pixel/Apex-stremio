use apex_addon_engine::AddonClient;
use eframe::egui::{self, Color32, RichText, Vec2};
use tokio::runtime::Runtime;

const PURPLE: Color32 = Color32::from_rgb(125, 104, 255);
const PANEL: Color32 = Color32::from_rgb(24, 26, 48);
const MUTED: Color32 = Color32::from_rgb(155, 162, 195);

struct ApexDesktop {
    runtime: Runtime,
    addon_url: String,
    addons: Vec<(String, String, String)>,
    status: String,
    active_tab: usize,
    search: String,
    selected_title: String,
}
impl Default for ApexDesktop {
    fn default() -> Self {
        let runtime = Runtime::new().expect("Tokio runtime");
        let client = AddonClient::default();
        let presets = [
            ("https://v3-cinemeta.strem.io/manifest.json", "Cinemeta"),
            ("https://watchhub.strem.io/manifest.json", "WatchHub"),
            ("https://torrentio.strem.fun/manifest.json", "Torrentio"),
        ];
        let mut addons = Vec::new();
        for (url, fallback) in presets {
            if let Ok(descriptor) = runtime.block_on(client.discover(url)) {
                addons.push((descriptor.manifest.name, descriptor.manifest_url.to_string(), descriptor.manifest.description.unwrap_or_default()));
            } else {
                addons.push((fallback.to_owned(), url.to_owned(), "Tap to retry this recommended add-on".to_owned()));
            }
        }
        Self { runtime, addon_url: String::new(), addons, status: "Your recommended add-ons are ready to connect.".into(), active_tab: 0, search: String::new(), selected_title: "Welcome to Apex".into() }
    }
}
impl eframe::App for ApexDesktop {
    fn update(&mut self, ctx: &egui::Context, _frame: &mut eframe::Frame) {
        let mut visuals = egui::Visuals::dark();
        visuals.panel_fill = Color32::from_rgb(12, 13, 27);
        visuals.window_fill = PANEL;
        visuals.extreme_bg_color = Color32::from_rgb(14, 16, 31);
        visuals.widgets.inactive.bg_fill = Color32::from_rgb(31, 34, 61);
        visuals.widgets.hovered.bg_fill = Color32::from_rgb(61, 53, 111);
        visuals.selection.bg_fill = PURPLE;
        ctx.set_visuals(visuals);

        egui::TopBottomPanel::top("topbar").exact_height(66.0).show(ctx, |ui| {
            ui.horizontal_centered(|ui| {
                ui.add_space(14.0);
                ui.heading(RichText::new("◆ APEX").size(25.0).strong().color(Color32::from_rgb(204, 197, 255)));
                ui.add_space(20.0);
                ui.label(RichText::new("DISCOVER").small().color(MUTED));
                ui.add_space(30.0);
                ui.add_sized([340.0, 34.0], egui::TextEdit::singleline(&mut self.search).hint_text("Search movies and series"));
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    ui.label(RichText::new("●  LOCAL MODE").small().color(Color32::from_rgb(113, 216, 170)));
                    ui.add_space(20.0);
                });
            });
        });

        egui::SidePanel::left("rail").resizable(false).exact_width(190.0).frame(egui::Frame::side_top_panel(&ctx.style()).fill(Color32::from_rgb(10, 11, 23)).inner_margin(egui::Margin::symmetric(14.0, 18.0))).show(ctx, |ui| {
            ui.add_space(10.0);
            for (index, label) in ["⌂   Home", "▣   Movies", "▤   Series", "✦   Add-ons", "◷   Library"].iter().enumerate() {
                let selected = self.active_tab == index;
                let response = ui.add_sized([ui.available_width(), 42.0], egui::Button::new(RichText::new(*label).color(if selected { Color32::WHITE } else { MUTED })).fill(if selected { Color32::from_rgb(54, 45, 100) } else { Color32::TRANSPARENT }).rounding(egui::Rounding::same(10.0)));
                if response.clicked() { self.active_tab = index; }
                ui.add_space(5.0);
            }
            ui.with_layout(egui::Layout::bottom_up(egui::Align::Min), |ui| {
                ui.label(RichText::new("APEX 0.1  •  NO ACCOUNT").small().color(MUTED));
            });
        });

        egui::CentralPanel::default().frame(egui::Frame::central_panel(&ctx.style()).inner_margin(egui::Margin::symmetric(22.0, 18.0))).show(ctx, |ui| {
            match self.active_tab {
                0 => {
                    ui.label(RichText::new("WELCOME BACK").small().color(PURPLE).strong());
                    ui.add_space(7.0);
                    ui.heading(RichText::new("Your universe of entertainment.").size(29.0).strong());
                    ui.label(RichText::new("Discover movies, series and community-powered catalogs in one place.").color(MUTED));
                    ui.add_space(20.0);
                    egui::Frame::group(ui.style()).fill(Color32::from_rgb(35, 34, 72)).rounding(egui::Rounding::same(18.0)).inner_margin(22.0).show(ui, |ui| {
                        ui.set_min_height(170.0);
                        ui.vertical(|ui| {
                            ui.label(RichText::new("APEX ORIGINAL").small().color(Color32::from_rgb(191, 181, 255)));
                            ui.add_space(10.0);
                            ui.heading(RichText::new("Find something\ngreat to watch.").size(27.0).color(Color32::WHITE));
                            ui.label(RichText::new("Your add-ons. Your catalogs. Your screen.").color(MUTED));
                            if ui.button("Browse movies  →").clicked() { self.active_tab = 1; }
                        });
                    });
                    ui.add_space(20.0);
                    ui.heading("Your connected add-ons");
                    ui.label(RichText::new(format!("{} community sources configured", self.addons.len())).color(MUTED));
                    ui.add_space(8.0);
                    for (name, url, description) in &self.addons {
                        egui::Frame::group(ui.style()).fill(PANEL).rounding(egui::Rounding::same(12.0)).inner_margin(12.0).show(ui, |ui| {
                            ui.horizontal(|ui| {
                                ui.label(RichText::new("✦").color(PURPLE).size(20.0));
                                ui.vertical(|ui| { ui.label(RichText::new(name).strong()); ui.label(RichText::new(description).small().color(MUTED)); });
                                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| { ui.label(RichText::new("READY").small().color(Color32::from_rgb(113, 216, 170))); });
                            });
                        });
                    }
                }
                1 | 2 => {
                    ui.heading(if self.active_tab == 1 { "Movies" } else { "Series" });
                    ui.label(RichText::new("Cinemeta catalogs will appear here when the desktop catalog view is connected.").color(MUTED));
                    ui.add_space(14.0);
                    ui.label(RichText::new("Your add-ons are connected. Full poster browsing and playback on Windows are still in development.").color(MUTED));
                }
                3 => {
                    ui.heading("Add-ons");
                    ui.label(RichText::new("Install Stremio-compatible community add-ons.").color(MUTED));
                    ui.add_space(14.0);
                    ui.horizontal(|ui| {
                        ui.add_sized([ui.available_width() - 110.0, 34.0], egui::TextEdit::singleline(&mut self.addon_url).hint_text("https://example.com/manifest.json"));
                        if ui.add_enabled(self.addon_url.starts_with("https://"), egui::Button::new("Connect")).clicked() {
                            match self.runtime.block_on(AddonClient::default().discover(&self.addon_url)) {
                                Ok(descriptor) => {
                                    let name = descriptor.manifest.name.clone();
                                    let url = descriptor.manifest_url.to_string();
                                    if !self.addons.iter().any(|(_, existing, _)| existing == &url) {
                                        self.addons.push((name.clone(), url, descriptor.manifest.description));
                                    }
                                    self.status = format!("Connected: {name}");
                                    self.addon_url.clear();
                                }
                                Err(error) => self.status = format!("Could not install add-on: {error}"),
                            }
                        }
                    });
                    ui.label(RichText::new(&self.status).color(MUTED));
                    ui.add_space(12.0);
                    for (name, url, description) in &self.addons {
                        egui::Frame::group(ui.style()).fill(PANEL).corner_radius(12.0).inner_margin(14.0).show(ui, |ui| {
                            ui.label(RichText::new(name).strong());
                            ui.label(RichText::new(description).small().color(MUTED));
                            ui.label(RichText::new(url).small().color(MUTED));
                        });
                    }
                }
                _ => {
                    ui.heading("Your library");
                    ui.label(RichText::new("Your local watchlist and viewing history. No account required.").color(MUTED));
                }
            }
        });
        let _ = (&self.selected_title, Vec2::ZERO);
    }
}
fn main() -> eframe::Result<()> {
    let options = eframe::NativeOptions {
        viewport: egui::ViewportBuilder::default().with_inner_size([1280.0, 800.0]).with_min_inner_size([900.0, 620.0]).with_title("Apex"),
        ..Default::default()
    };
    eframe::run_native("Apex", options, Box::new(|_cc| Ok(Box::new(ApexDesktop::default()))))
}
