[Setup]
AppId={{7A6F7D10-1C51-4E80-9D28-APEX00000001}
AppName=Apex
AppVersion=0.1.0
AppPublisher=Apex
DefaultDirName={autopf}\Apex
DefaultGroupName=Apex
OutputDir=dist
OutputBaseFilename=Apex-Setup-x64
ArchitecturesInstallIn64BitMode=x64
Compression=lzma2
SolidCompression=yes
WizardStyle=modern
UninstallDisplayIcon={app}\Apex.exe

[Files]
Source: "..\..\..\target\release\Apex.exe"; DestDir: "{app}"; Flags: ignoreversion

[Icons]
Name: "{group}\Apex"; Filename: "{app}\Apex.exe"
Name: "{autodesktop}\Apex"; Filename: "{app}\Apex.exe"; Tasks: desktopicon

[Tasks]
Name: "desktopicon"; Description: "Create a desktop shortcut"; GroupDescription: "Additional icons:"

[Run]
Filename: "{app}\Apex.exe"; Description: "Launch Apex"; Flags: postinstall nowait skipifsilent
