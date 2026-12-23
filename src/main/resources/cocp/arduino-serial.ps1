param(
    [Parameter(Mandatory = $true)]
    [string]$PortName
)

$ErrorActionPreference = 'Stop'
[Console]::InputEncoding = [Text.UTF8Encoding]::new($false)
[Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)
$serial = $null

try {
    if ($PortName -notmatch '^COM[1-9][0-9]*$') {
        throw 'Invalid COM port'
    }

    $serial = [System.IO.Ports.SerialPort]::new($PortName, 9600, 'None', 8, 'One')
    $serial.ReadTimeout = 3500
    $serial.WriteTimeout = 2000
    $serial.DtrEnable = $true
    $serial.NewLine = "`n"
    $serial.Open()
    Start-Sleep -Milliseconds 2200
    $serial.DiscardInBuffer()
    [Console]::WriteLine('READY')
    [Console]::Out.Flush()

    while ($null -ne ($line = [Console]::ReadLine())) {
        if ($line -notmatch '^SET [01]{8}$') {
            throw 'Invalid request'
        }

        $serial.DiscardInBuffer()
        $serial.WriteLine($line)
        $watch = [Diagnostics.Stopwatch]::StartNew()
        do {
            $reply = $serial.ReadLine().Trim()
            if ($watch.ElapsedMilliseconds -gt 4500) {
                throw 'Arduino response timeout'
            }
        } while ($reply -notmatch '^RESULT [01]$')

        [Console]::WriteLine($reply)
        [Console]::Out.Flush()
    }
} catch {
    [Console]::WriteLine('ERROR ' + $_.Exception.Message)
    [Console]::Out.Flush()
    exit 1
} finally {
    if ($null -ne $serial) {
        $serial.Dispose()
    }
}