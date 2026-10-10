import { useState, useEffect } from 'react';

const FIRST_LAUNCH_KEY = 'first_launch_completed';
const WIZARD_SKIPPED_KEY = 'wizard_skipped';

/**
 * First Launch Hook
 * 
 * İlk açılış wizard'ının gösterilip gösterilmeyeceğini yönetir
 * LocalStorage kullanarak durumu saklar
 */
export const useFirstLaunch = () => {
  const [shouldShowWizard, setShouldShowWizard] = useState(false);
  const [isLoading, setIsLoading] = useState(true);

  useEffect(() => {
    checkFirstLaunch();
  }, []);

  const checkFirstLaunch = () => {
    try {
      const completed = localStorage.getItem(FIRST_LAUNCH_KEY);
      const skipped = localStorage.getItem(WIZARD_SKIPPED_KEY);

      // Eğer tamamlanmamış ve skip edilmemişse göster
      if (!completed && !skipped) {
        setShouldShowWizard(true);
      }
    } catch (error) {
      console.error('First launch check hatası:', error);
    } finally {
      setIsLoading(false);
    }
  };

  const markAsCompleted = () => {
    try {
      localStorage.setItem(FIRST_LAUNCH_KEY, 'true');
      localStorage.setItem(WIZARD_SKIPPED_KEY, 'false');
      setShouldShowWizard(false);
      console.log('✅ First launch wizard tamamlandı');
    } catch (error) {
      console.error('First launch mark hatası:', error);
    }
  };

  const markAsSkipped = () => {
    try {
      localStorage.setItem(WIZARD_SKIPPED_KEY, 'true');
      setShouldShowWizard(false);
      console.log('⏭️ First launch wizard atlandı');
    } catch (error) {
      console.error('First launch skip hatası:', error);
    }
  };

  const resetFirstLaunch = () => {
    try {
      localStorage.removeItem(FIRST_LAUNCH_KEY);
      localStorage.removeItem(WIZARD_SKIPPED_KEY);
      setShouldShowWizard(true);
      console.log('🔄 First launch sıfırlandı');
    } catch (error) {
      console.error('First launch reset hatası:', error);
    }
  };

  const showWizardAgain = () => {
    try {
      localStorage.removeItem(WIZARD_SKIPPED_KEY);
      setShouldShowWizard(true);
      console.log('🔄 Wizard tekrar gösteriliyor');
    } catch (error) {
      console.error('Show wizard hatası:', error);
    }
  };

  return {
    shouldShowWizard,
    isLoading,
    markAsCompleted,
    markAsSkipped,
    resetFirstLaunch,
    showWizardAgain,
  };
};
