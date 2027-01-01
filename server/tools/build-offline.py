"""Build the standalone browser bundle without editing Android or the JVM sources.
Use a JDK 17, the project's Gradle compiler cache and the three JS klibs listed below.
Run from the repository root with the klib directory as argument.
"""
import os, subprocess, sys, tempfile
from pathlib import Path
cache = Path.home()/'.gradle/caches/modules-2/files-2.1'
def jar(module,version,group='org.jetbrains.kotlin'):
    return next((cache/group/module/version).glob('*/'+module+'-'+version+'.jar'))

kotlin='2.2.20'
cp=os.pathsep.join(map(str,[
    jar('kotlin-compiler-embeddable',kotlin),jar('kotlin-stdlib',kotlin),
    jar('kotlin-script-runtime',kotlin),jar('kotlin-reflect','1.6.10'),
    jar('kotlinx-coroutines-core-jvm','1.8.0','org.jetbrains.kotlinx')]))
cli=['java','-Xmx1500m','-cp',cp,'org.jetbrains.kotlin.cli.js.K2JSCompiler']
libs=os.pathsep.join(str(Path(sys.argv[1])/(lib+'.klib')) for lib in [
    'kotlin-stdlib-js-'+kotlin,'kotlinx-serialization-core-js-1.8.1','kotlinx-serialization-json-js-1.8.1'])
base=Path('src/main/kotlin/com/navidabbasian/kibord')
protocol='protocol'/base/'protocol'
server='server'/base/'server'
with tempfile.TemporaryDirectory() as tmp:
    root=Path(tmp)
    # Only use portable game DTOs. Online commitments and account data stay on the JVM.
    arena=(protocol/'Arena.kt').read_text().split('@Serializable data class Mission')[0]
    arena=arena.replace('NAMES("اسم‌فامیل", 2..8','NAMES("اسم‌فامیل", 2..12')
    arena=arena[:arena.index('object FairRoll')] + arena[arena.index('@Serializable data class ShelemView'):]
    (root/'Arena.kt').write_text('\n'.join(l for l in arena.splitlines() if not l.startswith('import java.')))
    board=(server/'BoardRounds.kt').read_text()
    board=board[:board.index('internal val shuffle:')] + '''
internal var shuffle: kotlin.random.Random = kotlin.random.Random.Default
internal var localColors = emptyList<LudoColor>()
internal var difficulty = DoozDifficulty.MEDIUM
''' + board[board.index('internal abstract class Round'):]
    board=board[:board.index('/** Commit before')] + '''
// Local dice are never submitted to a remote table.
internal class Dice : DiceRoller {
    var proof: RollProof? = null
    val commitment = ""
    var index = 0
    fun prepare(nonce:String, count:Int) {
        proof = RollProof(shuffle.nextLong().toString(), "", "", List(count){shuffle.nextInt(1,7)})
        index = 0
    }
    override fun roll() = requireNotNull(proof).dice[index++]
}

''' + board[board.index('internal class BackgammonRound'):]
    board=board.replace('private val colors = if (names.size == 2)', 'private val colors = if (localColors.size == names.size) localColors else if (names.size == 2)')
    (root/'Board.kt').write_text(board.replace('turn], DoozDifficulty.MEDIUM)', 'turn], difficulty)').replace('Draws.nonce()', '""'))
    sources=[*Path('engine/src/main/kotlin').rglob('*.kt'),protocol/'Validation.kt',
        *[server/(name+'Rounds.kt') for name in ['Party','Traditional','Card']],
        root/'Board.kt',root/'Arena.kt',Path('server/tools/Offline.kt')]
    subprocess.run(cli+['-libraries',libs,'-Xplugin='+str(jar('kotlin-serialization-compiler-plugin-embeddable',kotlin)),
        '-Xir-produce-klib-file','-ir-output-dir',tmp,'-ir-output-name','offline']+list(map(str,sources)),check=True)
    subprocess.run(cli+['-libraries',libs,'-Xir-produce-js','-Xir-dce','-Xinclude='+str(root/'offline.klib'),
        '-module-kind','es','-ir-output-dir',str(root/'js'),'-ir-output-name','offline'],check=True)
    Path('server/src/main/resources/web/offline.js').write_bytes((root/'js/offline.mjs').read_bytes())
