{
  const steps = document.querySelectorAll("#processen button")
  function selectStep(selected) {
    for (const step of steps) {
      step.setAttribute("aria-pressed", String(step === selected))
      document.getElementById(step.getAttribute("aria-controls")).hidden = step !== selected
    }
  }
  for (const step of steps) step.addEventListener("click", () => selectStep(step))
  selectStep(steps[0])
}
