$path = 'd:\Project\connexa_with_chatify\connexa_backend\chatify\src\main\java\alan\nguyen\controller\admin\AdminController.java'
$c = Get-Content $path
# Remove line 143 (index 142) which is the dangling @GET
$c = $c | Where-Object { $i++ -ne 142 }
# Also clean up lines 144-152 (the remnants)
# After removing line 143, indices shift. Let's just filter out the comment remnants.
$c = $c | Where-Object { $_ -notmatch 'REMOVED bad-words' -and $_ -notmatch 'REMOVED method body' -and $_ -notmatch 'REMOVED return' -and $_ -notmatch 'REMOVED words' -and $_ -notmatch 'REMOVED action' -and $_ -notmatch 'REMOVED scope' -and $_ -notmatch 'REMOVED build' -and $_ -notmatch 'DEPRECATED: Moved to ModerationKeywordController' }
# Remove empty lines that might be left
$c = $c | Where-Object { $_.Trim() -ne '' -or $prev -ne ''; $prev = $_.Trim() }
$c | Set-Content $path