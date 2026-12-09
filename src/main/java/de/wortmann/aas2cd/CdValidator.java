package de.wortmann.aas2cd;

import de.monticore.cd4code.CD4CodeMill;
import de.monticore.cd4code._symboltable.CD4CodeSymbolTableCompleter;
import de.monticore.cd4code.cocos.CD4CodeCoCosDelegator;
import de.monticore.cd4code.trafo.CD4CodeAfterParseTrafo;
import de.monticore.cdbasis._ast.ASTCDCompilationUnit;
import de.monticore.class2mc.OOClass2MCResolver;
import de.monticore.symbols.basicsymbols.BasicSymbolsMill;
import de.monticore.types.mccollectiontypes.types3.MCCollectionSymTypeRelations;
import de.se_rwth.commons.logging.Finding;
import de.se_rwth.commons.logging.Log;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Validates CD4Code text with the MontiCore CD4Code infrastructure: parsing, after-parse
 * transformation, symbol table creation and completion, and the default context conditions
 * (CoCos). Java types imported by the diagram (java.util, java.lang) are resolved from the
 * class path via class2mc.
 *
 * <p>{@code CD4CodeTool} of MontiCore 7.9.0 does not implement these steps, hence the chain is
 * assembled here.
 */
public final class CdValidator {

  /**
   * Result of a validation run.
   *
   * @param ast the parsed AST, empty if parsing failed
   * @param findings all errors and warnings reported by MontiCore
   */
  public record Result(Optional<ASTCDCompilationUnit> ast, List<Finding> findings) {

    /**
     * Whether the text parsed and no error was reported.
     *
     * @return true for valid CD4Code
     */
    public boolean isValid() {
      return ast.isPresent() && findings.stream().noneMatch(Finding::isError);
    }
  }

  /** Not instantiable: static methods only. */
  private CdValidator() {}

  /** Guards MontiCore's global state (mill, log) against concurrent validations. */
  private static final Object MONTICORE_LOCK = new Object();

  /**
   * Validates CD4Code text. MontiCore keeps global state (mill, log), hence validations are
   * serialized and reset that state on every call.
   *
   * @param cdText the class diagram as CD4Code text
   * @return the parsed AST and all findings
   */
  public static Result validate(String cdText) {
    synchronized (MONTICORE_LOCK) {
      return validateExclusively(cdText);
    }
  }

  /** The validation chain; callers hold {@link #MONTICORE_LOCK}. */
  private static Result validateExclusively(String cdText) {
    Log.init();
    Log.enableFailQuick(false);
    CD4CodeMill.reset();
    CD4CodeMill.init();
    CD4CodeMill.globalScope().clear();
    BasicSymbolsMill.initializePrimitives();
    BasicSymbolsMill.initializeString();
    BasicSymbolsMill.initializeObject();
    MCCollectionSymTypeRelations.init();
    OOClass2MCResolver javaTypes = new OOClass2MCResolver();
    CD4CodeMill.globalScope().addAdaptedTypeSymbolResolver(javaTypes);
    CD4CodeMill.globalScope().addAdaptedOOTypeSymbolResolver(javaTypes);
    Optional<ASTCDCompilationUnit> ast;
    try {
      ast = CD4CodeMill.parser().parse_String(cdText);
    } catch (IOException e) {
      Log.error("0xAC000 Could not parse generated class diagram: " + e.getMessage());
      ast = Optional.empty();
    }
    if (ast.isPresent() && Log.getErrorCount() == 0) {
      ASTCDCompilationUnit cu = ast.get();
      new CD4CodeAfterParseTrafo().transform(cu);
      CD4CodeMill.scopesGenitorDelegator().createFromAST(cu);
      cu.accept(new CD4CodeSymbolTableCompleter(cu).getTraverser());
      if (Log.getErrorCount() == 0) {
        new CD4CodeCoCosDelegator().getCheckerForAllCoCos().checkAll(cu);
      }
    }
    List<Finding> findings = new ArrayList<>(Log.getFindings());
    return new Result(ast, findings);
  }
}
