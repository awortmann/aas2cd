package de.wortmann.aas2cd;

import de.monticore.io.paths.MCPath;
import de.monticore.od4development.OD4DevelopmentMill;
import de.monticore.od4development._cocos.OD4DevelopmentCoCos;
import de.monticore.odbasis._ast.ASTODArtifact;
import de.monticore.symbols.basicsymbols.BasicSymbolsMill;
import de.se_rwth.commons.logging.Finding;
import de.se_rwth.commons.logging.Log;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Validates an object diagram with the MontiCore OD4Development infrastructure (artifact
 * {@code de.monticore.lang:od}): parsing, symbol table and the default CoCos, which check that
 * the object types exist in the imported class diagram and that links refer to existing objects.
 * The class diagram's symbol file ({@code .cdsym}, see
 * {@link CdValidator#validateAndStoreSymbols}) must lie in the given symbol folder.
 *
 * <p>Attributes, value types, roles and multiplicities are not checked by these CoCos; aas2cd
 * checks them itself ({@code OdConformance}).
 */
public final class OdValidator {

  /**
   * Result of a validation run.
   *
   * @param parsed whether the text could be parsed
   * @param findings all errors and warnings reported by MontiCore
   */
  public record Result(boolean parsed, List<Finding> findings) {

    /**
     * Whether the text parsed and no error was reported.
     *
     * @return true for a valid object diagram
     */
    public boolean isValid() {
      return parsed && findings.stream().noneMatch(Finding::isError);
    }
  }

  /** Not instantiable: static methods only. */
  private OdValidator() {}

  /**
   * Validates OD4Development text.
   *
   * @param odText the object diagram
   * @param symbolFolder folder containing the symbol file of the imported class diagram
   * @return all findings, and whether the text was parsed
   */
  public static Result validate(String odText, Path symbolFolder) {
    synchronized (CdValidator.MONTICORE_LOCK) {
      Log.init();
      Log.enableFailQuick(false);
      OD4DevelopmentMill.reset();
      OD4DevelopmentMill.init();
      OD4DevelopmentMill.globalScope().clear();
      BasicSymbolsMill.initializePrimitives();
      BasicSymbolsMill.initializeString();
      OD4DevelopmentMill.globalScope().setSymbolPath(new MCPath(symbolFolder));
      Optional<ASTODArtifact> ast;
      try {
        ast = OD4DevelopmentMill.parser().parse_String(odText);
      } catch (IOException e) {
        Log.error("0xAC001 Could not parse generated object diagram: " + e.getMessage());
        ast = Optional.empty();
      }
      if (ast.isPresent() && Log.getErrorCount() == 0) {
        OD4DevelopmentMill.scopesGenitorDelegator().createFromAST(ast.get());
        new OD4DevelopmentCoCos().getCheckerForAllCoCos().checkAll(ast.get());
      }
      return new Result(ast.isPresent(), new ArrayList<>(Log.getFindings()));
    }
  }
}
