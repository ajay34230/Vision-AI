#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
javac --release 17 -d "$OUT" app/src/main/java/dev/vision/mobile/{Workspace,SkillStore,AgentEngine,BatchAgent,ProviderEndpoint,ProviderTransport,ModelCatalog,ModelVault,EmbeddedEngine,NativeLlama,ProjectTools,AndroidBuildKit,GithubBuild,ProjectHistory,StudioUi,Monetization,CompletionGuard,PremiumCore,ModelDownloads,AgentDirectory,TransferRepository,TransferSupport,TransferAdvanced,ModelCatalogueAudit,ModelImport,ModelCompat,ModelHub,Conversations,ChatFormat,ChatAttachments,EditHistory,Projects}.java tests/*.java
for test in SkillStoreTest WorkspaceTest TransferRepositoryTest TransferSupportTest TransferAdvancedTest ModelCatalogueAuditTest dev.vision.mobile.AgentEngineTest dev.vision.mobile.BatchAgentTest dev.vision.mobile.OfflineCoreTest dev.vision.mobile.EmbeddedCoreTest dev.vision.mobile.ProjectToolsTest dev.vision.mobile.AndroidBuildKitTest dev.vision.mobile.GithubHistoryTest dev.vision.mobile.StudioUiTest dev.vision.mobile.MonetizationTest dev.vision.mobile.ReleaseAuditTest dev.vision.mobile.PremiumCoreTest dev.vision.mobile.ModelDownloadsTest dev.vision.mobile.ModelCatalogTest dev.vision.mobile.ModelImportTest dev.vision.mobile.TransferIntegrationTest dev.vision.mobile.CatalogPinTest dev.vision.mobile.ModelCompatTest dev.vision.mobile.InferenceLimitsTest dev.vision.mobile.TruncationTest dev.vision.mobile.MemoryEstimateTest dev.vision.mobile.StreamingTest dev.vision.mobile.ImportScreenTest dev.vision.mobile.ProjectArchiveTest dev.vision.mobile.ModelHubTest dev.vision.mobile.ConversationsTest dev.vision.mobile.ChatFormatTest dev.vision.mobile.ChatAttachmentsTest dev.vision.mobile.EditHistoryTest dev.vision.mobile.ProjectsTest; do
  java -cp "$OUT" "$test"
done
