# Checks that your project folder contains the NEW version of every changed file.
# Run it from the project folder (the one that contains "backend" and "frontend"):
#     powershell -ExecutionPolicy Bypass -File .\verify-update.ps1
$checks = @(
  @{ File = 'backend\src\main\java\com\intelliflow\service\AiService.java';        Text = 'public String getModel()' },
  @{ File = 'backend\src\main\java\com\intelliflow\service\AiService.java';        Text = 'public ChatResult ping()' },
  @{ File = 'backend\src\main\java\com\intelliflow\controller\AiController.java';  Text = 'ai.ping()' },
  @{ File = 'backend\src\main\java\com\intelliflow\config\TokenAuthFilter.java';   Text = 'shouldNotFilter' },
  @{ File = 'backend\src\main\java\com\intelliflow\config\SecurityConfig.java';    Text = '/api/ai/status' },
  @{ File = 'backend\src\main\java\com\intelliflow\service\ReviewService.java';    Text = 'private static String fit(' },
  @{ File = 'backend\src\main\resources\application.properties';                   Text = 'claude-haiku-5-5' },
  @{ File = 'backend\src\main\resources\application.properties';                   Text = 'spring.config.import' },
  @{ File = 'frontend\src\pages\AiSetupPage.jsx';                                  Text = 'Test connection' },
  @{ File = 'frontend\src\pages\ResultPage.jsx';                                   Text = 'ai-setup' },
  @{ File = 'frontend\src\App.jsx';                                                Text = 'AiSetupPage' },
  @{ File = 'frontend\src\api.js';                                                 Text = 'aiTest' }
)
$bad = 0
foreach ($c in $checks) {
  if (-not (Test-Path $c.File)) {
    Write-Host ("MISSING   " + $c.File) -ForegroundColor Red; $bad++
  } elseif (Select-String -Path $c.File -SimpleMatch -Pattern $c.Text -Quiet) {
    Write-Host ("ok        " + $c.File) -ForegroundColor Green
  } else {
    Write-Host ("OLD FILE  " + $c.File + "   (missing: " + $c.Text + ")") -ForegroundColor Red; $bad++
  }
}
if ($bad -eq 0) {
  Write-Host "`nAll checked files are the new version." -ForegroundColor Green
} else {
  Write-Host ("`n" + $bad + " file(s) are old or missing. Copy them again from the zip and choose 'Replace the files in the destination' (do NOT choose Skip).") -ForegroundColor Yellow
}
