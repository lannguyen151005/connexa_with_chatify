$content = Get-Content 'AdminController.java'
$newContent = $content | Where-Object { $_ -notmatch 'bad-words' -and $_ -notmatch 'getBadWords' }
$newContent | Set-Content 'AdminController.java'