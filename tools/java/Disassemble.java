import com.android.tools.smali.baksmali.Baksmali;
import com.android.tools.smali.baksmali.BaksmaliOptions;
import com.android.tools.smali.dexlib2.Opcodes;
import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile;

import java.io.File;

/** Standalone baksmali: Disassemble <in.dex> <out-dir> */
public class Disassemble {
    public static void main(String[] args) throws Exception {
        DexBackedDexFile dex = DexBackedDexFile.fromInputStream(Opcodes.forApi(28), new java.io.BufferedInputStream(new java.io.FileInputStream(args[0])));
        BaksmaliOptions options = new BaksmaliOptions();
        boolean ok = Baksmali.disassembleDexFile(dex, new File(args[1]), 1, options);
        System.out.println("disassembled " + args[0] + " -> " + args[1] + " ok=" + ok);
    }
}
