param(
    [string]$Config = "\\192.168.1.248\config",
    [string]$User = "homeassistant"
)
$ErrorActionPreference = "Stop"
$cred = Get-Credential -UserName $User -Message "Home Assistant Samba password"
New-PSDrive -Name TVHA -PSProvider FileSystem -Root $Config -Credential $cred -Scope Script | Out-Null
New-Item -ItemType Directory "TVHA:\tvhome" -Force | Out-Null
Copy-Item (Join-Path $PSScriptRoot "tvhome_keep.py") "TVHA:\tvhome\tvhome_keep.py" -Force
Write-Host "Copied tvhome_keep.py to $Config\tvhome\."
Write-Host "Now add the epg_urls line to $Config\secrets.yaml, then run shell_command.tvhome_keep."
Remove-PSDrive -Name TVHA
