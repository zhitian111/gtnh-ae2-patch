set -euo pipefail
P=${P:-"$HOME/.local/share/PrismLauncher"}
export PATH="$P/java/java-runtime-epsilon/bin:$PATH"
M=${M:-"$P/instances/GT_New_Horizons_2.8.4_Java_17-25/.minecraft/mods"}
L="$P/libraries"
A=${A:-"$PWD/../build/appliedenergistics2-rv3-beta-695-GTNH.jar"}
F=${FC_V5:-../terminal/build/ae2fc-1.4.120-gtnh.jar}
G=${GT_ORIGINAL:-"$M/gregtech-5.09.51.482.jar"}
ASM="$L/org/ow2/asm/asm/9.10.1/asm-9.10.1.jar:$L/org/ow2/asm/asm-tree/9.10.1/asm-tree-9.10.1.jar:$L/org/ow2/asm/asm-analysis/9.10.1/asm-analysis-9.10.1.jar"
CP="$L/it/unimi/dsi/fastutil/8.5.12/fastutil-8.5.12.jar:$L/com/google/guava/guava/17.0/guava-17.0.jar:$L/net/minecraftforge/forge/1.7.10-10.13.4.1614-1.7.10/forge-1.7.10-10.13.4.1614-1.7.10-universal.jar"
mkdir -p build/{tools,stubs,test,helper,candidate}
