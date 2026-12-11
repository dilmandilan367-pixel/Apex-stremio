use apex_addon_engine::AddonClient;
use eframe::egui;
use tokio::runtime::Runtime;

struct ApexDesktop {
    runtime: Runtime,
    addon_url: String,
    addons: Vec<(String, String)>,
    status: String,
    active_tab: usize,
}
impl Default for ApexDesktop {
    fn default() -> Self {
        Self { runtime: Runtime::new().expect("Tokio runtime"), addon_url: String::new(), addons: Vec::new(), status: "Add a community add-on using its HTTPS manifest URL.".into(), active_tab: 0 }
    }
}
impl eframe::App for ApexDesktop {
    fn update(&mut self, ctx: &egui::Context, _frame: &mut eframe::Frame) {
        egui::TopBottomPanel::top("top").show(ctx, |ui| {
            ui.horizontal(|ui| {
                ui.heading(egui::RichText::new("APEX").size(30.0).strong().color(egui::Color32::from_rgb(190, 205, 255)));
                ui.label(egui::RichText::new("STREAMING, REIMAGINED").small().color(egui::Color32::from_rgb(145, 160, 200)));
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| { ui.label("LOCAL-FIRST • NO ACCOUNT REQUIRED"); });
            });
        });
        egui::SidePanel::left("navigation").resizable(false).default_width(155.0).show(ctx, |ui| {
            ui.add_space(16.0);
            for (index, name) in ["Home", "Movies", "Series", "Add-ons", "Library"].iter().enumerate() {
                if ui.selectable_label(self.active_tab == index, *name).clicked() { self.active_tab = index; }
            }
            ui.with_layout(egui::Layout::bottom_up(egui::Align::Min), |ui| { ui.label(egui::RichText::new("APEX 0.1 • EARLY ACCESS").small().weak()); });
        });
        egui::CentralPanel::default().show(ctx, |ui| {
            ui.add_space(14.0);
            match self.active_tab {
                0 => {
                    ui.heading("Your next favorite.");
                    ui.label("A community-powered streaming hub, built around a Rust engine.");
                    ui.add_space(18.0);
                    ui.group(|ui| {
                        ui.heading("Welcome to Apex");
                        ui.label("Install compatible add-ons to bring catalogs and metadata into one place.");
                        ui.label("No sign-in. Your add-on list stays on this device.");
                    });
                }
                1 | 2 => {
                    ui.heading(if self.active_tab == 1 { "Movies" } else { "Series" });
                    ui.label("The desktop catalog and playback views are not implemented yet; use the Android app for catalog browsing.");
                }
                3 => {
                    ui.heading("Add-on library");
                    ui.label("Connect Stremio-compatible community add-ons.");
                    ui.horizontal(|ui| {
                        ui.add_sized([ui.available_width() - 112.0, 34.0], egui::TextEdit::singleline(&mut self.addon_url).hint_text("https://example.com/manifest.json"));
                        if ui.add_enabled(self.addon_url.starts_with("https://"), egui::Button::new("Install")).clicked() {
                            let client = AddonClient::default();
                            match self.runtime.block_on(client.discover(&self.addon_url)) {
                                Ok(descriptor) => {
                                    let name = descriptor.manifest.name.clone();
                                    let url = descriptor.manifest_url.to_string();
                                    if !self.addons.iter().any(|(_, existing)| existing == &url) { self.addons.push((name.clone(), url)); }
                                    self.status = format!("Connected: {name}");
                                    self.addon_url.clear();
                                }
                                Err(error) => self.status = format!("Could not install add-on: {error}"),
                            }
                        }
                    });
                    ui.label(&self.status);
                    ui.add_space(12.0);
                    ui.heading(format!("Installed ({})", self.addons.len()));
                    for (name, url) in &self.addons { ui.group(|ui| { ui.strong(name); ui.small(url); }); }
                }
                _ => { ui.heading("Your library"); ui.label("Your local watchlist and viewing history will be stored on this device."); }
            }
        });
    }
}
fn main() -> eframe::Result<()> {
    let options = eframe::NativeOptions {
        viewport: egui::ViewportBuilder::default().with_inner_size([1180.0, 760.0]).with_min_inner_size([860.0, 600.0]).with_title("Apex"),
        ..Default::default()
    };
    eframe::run_native("Apex", options, Box::new(|_cc| Ok(Box::new(ApexDesktop::default()))))
}
