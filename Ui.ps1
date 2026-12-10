Add-Type -AssemblyName PresentationFramework

# --- Update these paths to match your actual .bat file locations ---
$scriptUpload = "F:\Home\Skylanders Dump\Skylanders-NFC\upload repo.bat"
$scriptUpdate = "F:\Home\Skylanders Dump\Skylanders-NFC\update repo.bat"

# Define the UI Layout (XAML)
[xml]$xaml = @"
<Window xmlns="http://schemas.microsoft.com/winfx/2006/xaml/presentation"
        xmlns:x="http://schemas.microsoft.com/winfx/2006/xaml"
        Title="Skylanders-NFC Repo Manager" Height="420" Width="550"
        WindowStartupLocation="CenterScreen" Background="#121212">
    <Grid Margin="20">
        <Grid.RowDefinitions>
            <RowDefinition Height="Auto"/>
            <RowDefinition Height="Auto"/>
            <RowDefinition Height="*"/>
        </Grid.RowDefinitions>

        <!-- Header -->
        <TextBlock Text="Skylanders-NFC Repo Manager" FontSize="20" FontWeight="Bold"
                   Foreground="#1DB954" Margin="0,0,0,15" HorizontalAlignment="Center"/>

        <!-- Action Buttons -->
        <UniformGrid Grid.Row="1" Columns="2" Margin="0,0,0,15">
            <Button Name="btnUpload" Content="Upload Repo" Height="38" Margin="0,0,6,0"
                    Background="#1DB954" Foreground="White" FontWeight="Bold" Cursor="Hand"/>
            <Button Name="btnUpdate" Content="Update Repo" Height="38" Margin="6,0,0,0"
                    Background="#282828" Foreground="White" FontWeight="Bold" Cursor="Hand"/>
        </UniformGrid>

        <!-- Output Log Terminal -->
        <Border Grid.Row="2" Background="#000000" CornerRadius="5" Padding="10">
            <ScrollViewer VerticalScrollBarVisibility="Auto">
                <TextBox Name="txtOutput" Background="Transparent" Foreground="#00FF00"
                         BorderThickness="0" TextWrapping="Wrap" IsReadOnly="True"
                         FontFamily="Consolas" FontSize="12" Text="Ready... Click an action above.`n"/>
            </ScrollViewer>
        </Border>
    </Grid>
</Window>
"@

# Read & Parse XAML
$reader = New-Object System.Xml.XmlNodeReader $xaml
$window = [Windows.Markup.XamlReader]::Load($reader)

# Get Controls
$btnUpload = $window.FindName("btnUpload")
$btnUpdate = $window.FindName("btnUpdate")
$txtOutput = $window.FindName("txtOutput")

# Helper function to run a .bat script and print output to the log window
function Run-RepoScript {
    param (
        [string]$ScriptName,
        [string]$FilePath
    )

    $txtOutput.AppendText("`n[$(Get-Date -Format 'HH:mm:ss')] Starting $ScriptName...`n")

    if (-not (Test-Path -Path $FilePath)) {
        $txtOutput.AppendText("[ERROR] Script file not found: $FilePath`n")
        $txtOutput.ScrollToEnd()
        return
    }

    try {
        # Pipe empty input so 'pause' inside .bat files doesn't hang waiting for Enter
        $result = "" | & cmd.exe /c "`"$FilePath`"" 2>&1 | Out-String
        $txtOutput.AppendText($result)
        $txtOutput.AppendText("[SUCCESS] $ScriptName finished.`n")
    }
    catch {
        $txtOutput.AppendText("[ERROR] Failed to run script: $_`n")
    }

    $txtOutput.ScrollToEnd()
}

# Button Click Events
$btnUpload.Add_Click({ Run-RepoScript -ScriptName "Upload" -FilePath $scriptUpload })
$btnUpdate.Add_Click({ Run-RepoScript -ScriptName "Update" -FilePath $scriptUpdate })

# Display Window
$window.ShowDialog() | Out-Null
