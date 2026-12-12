' Starts the market app with no console window. The Start menu shortcut points here.
dir = CreateObject("Scripting.FileSystemObject").GetParentFolderName(WScript.ScriptFullName)
CreateObject("WScript.Shell").Run "bun """ & dir & "\server.ts""", 0, False
