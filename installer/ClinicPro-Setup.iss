; ============================================================
; ClinicPro — Unified Private Doctors Platform (EL GOLEA DEV)
; Installer — Inno Setup 7 (compiled on the owner's PC).
; Pattern: PhonePro-Setup.iss (same publisher, same conventions),
; product settings are ClinicPro's own. No PhonePro secret, token
; or path is reused here.
; ============================================================

#define MyAppName "ClinicPro"
#define MyAppTitle "ClinicPro — Private Doctors"
#define MyAppVersion "1.3.2"
#define MyAppPublisher "EL GOLEA DEV"
#define MyAppExeName "ClinicPro"
#define SourceDir "package"

[Setup]
AppId={{34AFB3A4-AD99-498C-AE36-59822EAD1B78}
AppName={#MyAppTitle}
AppVersion={#MyAppVersion}
AppVerName={#MyAppTitle} {#MyAppVersion}
AppPublisher={#MyAppPublisher}
AppPublisherURL=https://elgoleadev.com

DefaultDirName=C:\ClinicPro
DefaultGroupName={#MyAppTitle}
DisableProgramGroupPage=yes

ArchitecturesAllowed=x64compatible

WizardStyle=modern
WizardSizePercent=120,120
PrivilegesRequired=admin

OutputDir=Output
OutputBaseFilename=ClinicPro-Setup-v{#MyAppVersion}
Compression=lzma2/ultra64
SolidCompression=yes

Uninstallable=yes
UninstallDisplayName={#MyAppTitle}
UninstallDisplayIcon={app}\desktop\icon.ico
CloseApplications=yes
RestartApplications=no

SetupLogging=yes
SetupIconFile=package\desktop\icon.ico
ShowLanguageDialog=yes
UsedUserAreasWarning=no

[Languages]
Name: "arabic"; MessagesFile: "compiler:Languages\Arabic.isl"
Name: "french"; MessagesFile: "compiler:Languages\French.isl"

[CustomMessages]
arabic.WelcomeTitle=مرحباً بك في معالج تثبيت ClinicPro
arabic.WelcomeDesc=برنامج الأطباء الخواص الموحد — ملف المريض، الأجندة، الفحص، الوصفة، الصندوق والتقارير. يعمل دون إنترنت.
arabic.RunApp=تشغيل برنامج ClinicPro الآن
french.WelcomeTitle=Bienvenue dans l'assistant d'installation ClinicPro
french.WelcomeDesc=Plateforme unifiée des médecins privés — dossier patient, agenda, consultation, ordonnance, caisse et rapports. Fonctionne hors ligne.
french.RunApp=Lancer ClinicPro maintenant

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"; Flags: unchecked

[Files]
; Backend (Spring Boot executable jar)
Source: "{#SourceDir}\backend\clinicpro-backend-1.0.0-SNAPSHOT-exec.jar"; DestDir: "{app}\backend"; Flags: ignoreversion
; Desktop shell (Electron source) + Electron runtime
Source: "{#SourceDir}\desktop\main.js"; DestDir: "{app}\desktop"; Flags: ignoreversion
Source: "{#SourceDir}\desktop\preload.js"; DestDir: "{app}\desktop"; Flags: ignoreversion
Source: "{#SourceDir}\desktop\splash.html"; DestDir: "{app}\desktop"; Flags: ignoreversion
Source: "{#SourceDir}\desktop\package.json"; DestDir: "{app}\desktop"; Flags: ignoreversion
Source: "{#SourceDir}\desktop\icon.ico"; DestDir: "{app}\desktop"; Flags: ignoreversion
Source: "{#SourceDir}\desktop\electron\*"; DestDir: "{app}\desktop\electron"; Flags: ignoreversion recursesubdirs createallsubdirs
; Launcher + task helpers
Source: "{#SourceDir}\ClinicPro.ps1"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#SourceDir}\ClinicPro-Start.bat"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#SourceDir}\ClinicPro-App.vbs"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#SourceDir}\scripts\Install-Task.ps1"; DestDir: "{app}\scripts"; Flags: ignoreversion
Source: "{#SourceDir}\scripts\Uninstall-Task.ps1"; DestDir: "{app}\scripts"; Flags: ignoreversion

[Dirs]
Name: "{app}\run\data"; Permissions: users-full
Name: "{app}\backend"; Permissions: users-full

[Icons]
Name: "{group}\{#MyAppTitle}"; Filename: "{sys}\wscript.exe"; Parameters: """{app}\ClinicPro-App.vbs"""; WorkingDir: "{app}"; IconFilename: "{app}\desktop\icon.ico"
Name: "{group}\{cm:UninstallProgram,{#MyAppTitle}}"; Filename: "{uninstallexe}"
Name: "{autodesktop}\{#MyAppTitle}"; Filename: "{sys}\wscript.exe"; Parameters: """{app}\ClinicPro-App.vbs"""; WorkingDir: "{app}"; IconFilename: "{app}\desktop\icon.ico"; Tasks: desktopicon

[Run]
Filename: "powershell.exe"; Parameters: "-NoProfile -ExecutionPolicy Bypass -File ""{app}\scripts\Install-Task.ps1"" -InstallDir ""{app}"""; Flags: runhidden
Filename: "{sys}\wscript.exe"; Parameters: """{app}\ClinicPro-App.vbs"""; Description: "{cm:RunApp}"; Flags: nowait postinstall skipifsilent

[UninstallRun]
Filename: "powershell.exe"; Parameters: "-NoProfile -ExecutionPolicy Bypass -File ""{app}\scripts\Uninstall-Task.ps1"" -InstallDir ""{app}"""; Flags: runhidden

[UninstallDelete]
; Runtime files the app creates (database, logs) are not part of the install
; payload, so Inno would leave them behind by default. The whole run\ tree
; is the app's runtime state and is removed with the install.
Type: filesandordirs; Name: "{app}\run"

[Code]
{ Java 21+ is required: the backend is a Spring Boot jar run with the
  installed java. The check reads "java -version" (stderr) and parses the
  major version from the first quoted number, e.g. java version "21.0.12". }
function JavaMajorVersion(): Integer;
var
  TmpFile: String;
  ResultCode: Integer;
  Output: AnsiString;
  S: String;
  P: Integer;
begin
  Result := 0;
  TmpFile := ExpandConstant('{tmp}\javaver.txt');
  if Exec('cmd.exe', '/c java -version 2> "' + TmpFile + '"', '', SW_HIDE, ewWaitUntilTerminated, ResultCode) then
  begin
    if LoadStringFromFile(TmpFile, Output) then
    begin
      S := Output;
      P := Pos('"', S);
      if P > 0 then
      begin
        Delete(S, 1, P);
        P := Pos('.', S);
        if P > 0 then
          Result := StrToIntDef(Copy(S, 1, P - 1), 0);
      end;
    end;
  end;
end;

function InitializeSetup(): Boolean;
var
  V: Integer;
begin
  Result := True;
  V := JavaMajorVersion();
  if V < 21 then
  begin
    MsgBox('ClinicPro needs Java 21 or newer to run.' + #13#10 +
      'Java 21 ou plus récent est requis pour ClinicPro.' + #13#10 +
      'يلزم Java 21 أو أحدث لتشغيل ClinicPro.' + #13#10#13#10 +
      'Install Java 21 (https://adoptium.net) then run this setup again.',
      mbError, MB_OK);
    Result := False;
  end;
end;
